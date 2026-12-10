[CmdletBinding()]
param(
    [switch]$Preflight,
    [switch]$PasAPas
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$script:ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$script:ComposeFile = Join-Path $script:ProjectRoot 'docker-compose.yml'
$script:GatewayUrl = 'http://localhost:8080'
$script:Headers = @{}
$script:InstructorContainerId = $null
$script:InstructorNetwork = $null
$script:NetworkDisconnected = $false
$script:GatewayNeedsRefresh = $false
$script:OriginalInstructorScale = 1

function Invoke-Compose {
    param(
        [string[]]$Arguments,
        [switch]$Quiet,
        [switch]$CaptureOutput
    )

    $previousErrorActionPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        if ($Quiet) {
            $output = & docker compose -f $script:ComposeFile @Arguments 2>&1
        }
        else {
            $output = & docker compose -f $script:ComposeFile @Arguments
        }
        $exitCode = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previousErrorActionPreference
    }
    if ($exitCode -ne 0) {
        throw "Échec de docker compose $($Arguments -join ' '). $(@($output) -join ' ')"
    }
    if ($CaptureOutput -or -not $Quiet) {
        return $output
    }
}

function Invoke-Docker {
    param(
        [string[]]$Arguments,
        [switch]$Quiet
    )

    $previousErrorActionPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        if ($Quiet) {
            $output = & docker @Arguments 2>&1
        }
        else {
            $output = & docker @Arguments
        }
        $exitCode = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previousErrorActionPreference
    }
    if ($exitCode -ne 0) {
        throw "Échec de docker $($Arguments -join ' '). $(@($output) -join ' ')"
    }
    if (-not $Quiet) {
        return $output
    }
}

function Get-ApiKey {
    if (-not [string]::IsNullOrWhiteSpace($env:GATEWAY_API_KEY)) {
        return $env:GATEWAY_API_KEY
    }

    $envFile = Join-Path $script:ProjectRoot '.env'
    if (Test-Path $envFile) {
        $line = Get-Content $envFile | Where-Object { $_ -match '^\s*GATEWAY_API_KEY\s*=' } | Select-Object -First 1
        if ($line -match '^\s*GATEWAY_API_KEY\s*=\s*(.*?)\s*$') {
            return $Matches[1].Trim('"').Trim("'")
        }
    }
    return 'local-demo-key'
}

function Get-ComposeContainerIds {
    param([string]$Service)

    $ids = @(Invoke-Compose -Arguments @('ps', '-q', $Service) | Where-Object { -not [string]::IsNullOrWhiteSpace($_) })
    if ($ids.Count -eq 0) {
        throw "Le conteneur '$Service' est introuvable. Démarre d'abord Docker Compose."
    }
    return $ids
}

function Wait-ComposeServiceHealthy {
    param(
        [string]$Service,
        [int]$TimeoutSeconds = 240
    )

    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    do {
        $ids = @(Get-ComposeContainerIds -Service $Service)
        $allHealthy = $true
        foreach ($id in $ids) {
            $health = & docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $id
            if ($LASTEXITCODE -ne 0) {
                throw "Impossible de lire l'état du conteneur '$Service'."
            }
            if (([string]$health).Trim() -ne 'healthy') {
                $allHealthy = $false
                break
            }
        }
        if ($allHealthy) {
            return
        }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)

    throw "Le service '$Service' n'est pas devenu sain dans le délai de $TimeoutSeconds secondes."
}

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [object]$Body,
        [int]$TimeoutSeconds = 40
    )

    $request = @{
        Uri             = "$script:GatewayUrl$Path"
        Method          = $Method
        Headers         = $script:Headers
        UseBasicParsing = $true
        TimeoutSec      = $TimeoutSeconds
    }
    if ($null -ne $Body) {
        $request.ContentType = 'application/json'
        $request.Body = $Body | ConvertTo-Json -Depth 8 -Compress
    }

    $watch = [Diagnostics.Stopwatch]::StartNew()
    $status = 0
    $content = ''
    $errorText = ''
    try {
        $response = Invoke-WebRequest @request
        $status = [int]$response.StatusCode
        $content = [string]$response.Content
    }
    catch {
        $errorText = $_.Exception.Message
        $response = $_.Exception.Response
        if ($null -ne $response -and $response.GetType().FullName -eq 'System.Net.Http.HttpResponseMessage') {
            $status = [int]$response.StatusCode
            $content = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        }
        elseif ($null -ne $response -and $null -ne $response.StatusCode) {
            $status = [int]$response.StatusCode
            try {
                $reader = New-Object System.IO.StreamReader($response.GetResponseStream())
                $content = $reader.ReadToEnd()
                $reader.Dispose()
            }
            catch {
                $content = ''
            }
        }
    }
    $watch.Stop()

    return [PSCustomObject]@{
        StatusCode     = $status
        ElapsedSeconds = [Math]::Round($watch.Elapsed.TotalSeconds, 2)
        Content        = $content
        Error          = $errorText
    }
}

function Assert-Status {
    param(
        [string]$Scenario,
        [object]$Result,
        [int]$ExpectedStatus
    )

    if ($Result.StatusCode -ne $ExpectedStatus) {
        throw "$Scenario : HTTP $ExpectedStatus attendu, HTTP $($Result.StatusCode) reçu. $($Result.Error)"
    }
    Write-Host ("[OK] {0}: HTTP {1}, {2}s" -f $Scenario, $Result.StatusCode, $Result.ElapsedSeconds) -ForegroundColor Green
}

function Get-CourseMetric {
    param(
        [string]$Metric,
        [hashtable]$Labels
    )

    $lines = Invoke-Compose -Arguments @(
        'exec', '-T', 'course-service', 'wget', '-q', '-O', '-',
        'http://localhost:8081/actuator/prometheus'
    )
    $metricPrefix = [regex]::Escape($Metric) + '\{(?<labels>[^}]*)\}\s+(?<value>[-+]?\d+(?:\.\d+)?(?:[eE][-+]?\d+)?)'
    foreach ($line in $lines) {
        if ($line -match $metricPrefix) {
            $parsedLabels = $Matches['labels']
            $parsedValue = $Matches['value']
            $matchesLabels = $true
            foreach ($key in $Labels.Keys) {
                $expectedLabel = [regex]::Escape(('{0}="{1}"' -f $key, $Labels[$key]))
                if ($parsedLabels -notmatch $expectedLabel) {
                    $matchesLabels = $false
                    break
                }
            }
            if ($matchesLabels) {
                return [double]::Parse($parsedValue, [Globalization.CultureInfo]::InvariantCulture)
            }
        }
    }
    return $null
}

function Get-InstructorCircuitOpen {
    $value = Get-CourseMetric -Metric 'resilience4j_circuitbreaker_state' -Labels @{
        name  = 'instructorService'
        state = 'open'
    }
    return ($null -ne $value -and $value -eq 1)
}

function Get-InstructorRetryFailures {
    $value = Get-CourseMetric -Metric 'resilience4j_retry_calls_total' -Labels @{
        name = 'instructorService'
        kind = 'failed_with_retry'
    }
    if ($null -eq $value) {
        return 0
    }
    return $value
}

function Get-InstructorRetryEvents {
    $lines = Invoke-Compose -Arguments @(
        'logs', '--no-color', '--since', '30s', 'course-service'
    ) -Quiet -CaptureOutput
    return @($lines | Where-Object {
        $_ -match 'RETRY_ATTEMPT service=instructorService retry=\d+ waitMs=\d+'
    })
}

function Get-RegisteredInstructorNames {
    try {
        $registry = Invoke-RestMethod -Uri 'http://localhost:8761/eureka/apps/INSTRUCTOR-SERVICE' `
            -Headers @{ Accept = 'application/json' } -TimeoutSec 5
        return @($registry.application.instance |
            Where-Object { $_.status -eq 'UP' } |
            ForEach-Object { [string]$_.hostName })
    }
    catch {
        Write-Verbose "Eureka has not registered instructor instances yet: $($_.Exception.Message)"
        return @()
    }
}

function Restart-GatewayForDiscovery {
    $null = Invoke-Compose -Arguments @('restart', 'api-gateway') -Quiet
    Wait-ComposeServiceHealthy -Service 'api-gateway'
    $script:GatewayNeedsRefresh = $false
}

function Restore-NetworkAndScale {
    $restoreErrors = New-Object 'System.Collections.Generic.List[string]'

    if ($script:NetworkDisconnected) {
        try {
            $null = Invoke-Docker -Arguments @(
                'network', 'connect', '--alias', 'instructor-service',
                $script:InstructorNetwork, $script:InstructorContainerId
            ) -Quiet
            $script:NetworkDisconnected = $false
        }
        catch {
            $restoreErrors.Add("Impossible de reconnecter le service Moniteurs : $($_.Exception.Message)")
        }
    }

    try {
        $null = Invoke-Compose -Arguments @(
            'up', '-d', '--scale', "instructor-service=$script:OriginalInstructorScale", 'instructor-service'
        ) -Quiet
        if ($script:OriginalInstructorScale -ne 1) {
            $script:GatewayNeedsRefresh = $true
        }
    }
    catch {
        $restoreErrors.Add("Impossible de restaurer le nombre initial d'instances Moniteurs : $($_.Exception.Message)")
    }

    if ($script:GatewayNeedsRefresh) {
        try {
            Restart-GatewayForDiscovery
        }
        catch {
            $restoreErrors.Add("Impossible de rafraîchir la découverte de la Gateway : $($_.Exception.Message)")
        }
    }

    if ($restoreErrors.Count -gt 0) {
        throw "La remise en état automatique a échoué : $($restoreErrors -join '; ')"
    }
}

function Wait-PresentationStep {
    param([string]$StepName)

    if ($PasAPas) {
        Write-Host ("`n[PAUSE] Présente l'étape « {0} » et sa preuve avant de continuer." -f $StepName) -ForegroundColor Yellow
        $null = Read-Host 'Appuie sur Entrée pour lancer cette étape (Ctrl+C pour interrompre)'
    }
}

$script:Headers = @{ 'X-API-Key' = (Get-ApiKey) }

Write-Host "`nDÉMONSTRATION DE SOUTENANCE - parcours guidé" -ForegroundColor Cyan
Write-Host 'OBJECTIF : prouver CQRS, Eureka/Load Balancer, Rate Limiter, Retry et Circuit Breaker.'
Write-Host 'AVANT DE COMMENCER : Docker Compose doit être démarré et les services doivent être sains.'
Write-Host 'EFFETS : crée des données conservées dans MySQL/Axon et modifie temporairement les instances/le réseau Moniteurs.'
Write-Host 'REMISE EN ÉTAT : le script restaure le réseau et le nombre initial d''instances; il ne supprime aucune donnée.'
Write-Host 'MODE : utilisez -PasAPas pour expliquer chaque preuve avant de lancer l''étape correspondante.'
Write-Host 'LÉGENDE : [ACTION] = opération; [PREUVE] ou [OK] = résultat vérifiable à montrer au professeur.'
Write-Host "`nÉTAPE 0/4 - Vérifier que l'environnement est prêt" -ForegroundColor Cyan
Wait-PresentationStep -StepName '0/4 - vérification de départ'
foreach ($service in @('api-gateway', 'course-service', 'instructor-service', 'piste-service', 'mysql')) {
    Wait-ComposeServiceHealthy -Service $service
}

$preflightResult = Invoke-Api -Method 'Get' -Path '/api/courses' -Body $null
Assert-Status -Scenario 'Vérification de la Gateway et du service Cours' -Result $preflightResult -ExpectedStatus 200
Write-Host '[PREUVE] Le point de départ est fonctionnel avant toute démonstration.' -ForegroundColor Green
if ($Preflight) {
    Write-Host 'Précontrôle terminé; aucune panne ni aucun scénario de démonstration n''a été lancé.' -ForegroundColor Cyan
    return
}

$script:OriginalInstructorScale = (Get-ComposeContainerIds -Service 'instructor-service').Count
$demoFailure = $null
$restoreFailure = $null
try {
    Write-Host "`nPRÉPARATION - démarrer deux instances du service Moniteurs." -ForegroundColor Cyan
    Write-Host '[PREUVE ATTENDUE] Les deux instances sont saines et enregistrées dans Eureka.'
    Wait-PresentationStep -StepName 'préparation - démarrage de deux instances Instructor'
    $script:GatewayNeedsRefresh = $true
    $null = Invoke-Compose -Arguments @('up', '-d', '--scale', 'instructor-service=2', 'instructor-service') -Quiet
    Wait-ComposeServiceHealthy -Service 'instructor-service'

    $scaledInstructorIds = @(Get-ComposeContainerIds -Service 'instructor-service')
    $expectedHosts = @($scaledInstructorIds | ForEach-Object {
        (& docker inspect --format '{{.Config.Hostname}}' $_).Trim()
    })
    $registeredInstances = @()
    $deadline = [DateTime]::UtcNow.AddSeconds(45)
    do {
        $registeredNames = @(Get-RegisteredInstructorNames)
        $registeredInstances = @($expectedHosts | Where-Object { $registeredNames -contains $_ })
        if ($registeredInstances.Count -ge 2) {
            break
        }
        Start-Sleep -Seconds 1
    } while ([DateTime]::UtcNow -lt $deadline)
    if ($registeredInstances.Count -lt 2) {
        throw 'Eureka n''a pas enregistré les deux instances Moniteurs comme disponibles dans les 45 secondes.'
    }
    Restart-GatewayForDiscovery

    $script:InstructorContainerId = (Get-ComposeContainerIds -Service 'instructor-service' | Select-Object -First 1)
    $networkNames = & docker inspect --format '{{range $name, $network := .NetworkSettings.Networks}}{{$name}}{{end}}' $script:InstructorContainerId
    if ($LASTEXITCODE -ne 0 -or -not $networkNames) {
        throw 'Impossible de déterminer le réseau Docker du service Moniteurs.'
    }
    $script:InstructorNetwork = ([string]($networkNames | Select-Object -First 1)).Trim()

    $runId = Get-Date -Format 'yyyyMMddHHmmss'
    Write-Host "`nPRÉPARATION - créer un moniteur et une piste ouverts pour le cours de démonstration." -ForegroundColor Cyan
    Write-Host '[À EXPLIQUER] Le cours doit référencer un moniteur existant et une piste ouverte.'
    Wait-PresentationStep -StepName 'préparation - création des données de référence'
    $instructorResult = Invoke-Api -Method 'Post' -Path '/api/instructors' -Body @{
        fullName = "Defense Demo $runId"
    }
    Assert-Status -Scenario 'Création du moniteur de démonstration' -Result $instructorResult -ExpectedStatus 201
    $instructor = $instructorResult.Content | ConvertFrom-Json

    $pisteResult = Invoke-Api -Method 'Post' -Path '/api/pistes' -Body @{
        name         = "Defense Demo $runId"
        difficulty   = 'GREEN'
        lengthKm     = 3.5
        slopePercent = 12
        open         = $true
    }
    Assert-Status -Scenario 'Création de la piste de démonstration' -Result $pisteResult -ExpectedStatus 201
    $piste = $pisteResult.Content | ConvertFrom-Json
    Write-Host ("[PREUVE] Données créées : instructorId={0}, pisteId={1} (piste ouverte)." -f $instructor.id, $piste.id) -ForegroundColor Green

    $instructorRead = Invoke-Api -Method 'Get' -Path "/api/instructors/$($instructor.id)" -Body $null
    Assert-Status -Scenario 'Lecture REST du moniteur via la Gateway' -Result $instructorRead -ExpectedStatus 200
    $pisteRead = Invoke-Api -Method 'Get' -Path "/api/pistes/$($piste.id)" -Body $null
    Assert-Status -Scenario 'Lecture REST de la piste via la Gateway' -Result $pisteRead -ExpectedStatus 200

    function New-CourseBody {
        param([string]$Name)
        return @{
            name         = $Name
            level        = 1
            type         = 'INDIVIDUAL'
            support      = 'SKI'
            price        = 45.00
            instructorId = [long]$instructor.id
            pisteId      = [long]$piste.id
        }
    }

    Write-Host "`nÉTAPE 1/4 - APPELS REST, COMMANDE CQRS ET PROJECTION" -ForegroundColor Cyan
    Write-Host '[ACTION] Envoyer POST /api/courses; Course vérifie le moniteur et la piste par REST/Feign avant d''envoyer la commande à Axon.'
    Write-Host '[PREUVE À MONTRER] POST=202, courseId, puis GET=200 contenant les mêmes instructorId et pisteId.'
    Write-Host '[À EXPLIQUER] 202 signifie que les vérifications REST et la commande ont réussi. Le GET confirme que l''événement Axon a alimenté la projection CQRS.'
    Wait-PresentationStep -StepName '1/4 - CQRS et communication REST'
    $courseBody = New-CourseBody -Name "CQRS Demo $runId"
    $createdResult = Invoke-Api -Method 'Post' -Path '/api/courses' -Body $courseBody
    Assert-Status -Scenario 'Commande de création du cours acceptée' -Result $createdResult -ExpectedStatus 202
    $created = $createdResult.Content | ConvertFrom-Json

    $courseView = $null
    $deadline = [DateTime]::UtcNow.AddSeconds(20)
    do {
        Start-Sleep -Milliseconds 500
        $viewResult = Invoke-Api -Method 'Get' -Path "/api/courses/$($created.courseId)" -Body $null
        if ($viewResult.StatusCode -eq 200) {
            $courseView = $viewResult.Content | ConvertFrom-Json
            break
        }
    } while ([DateTime]::UtcNow -lt $deadline)
    if ($null -eq $courseView) {
        throw 'La projection CQRS n''a pas retourné le cours créé dans les 20 secondes.'
    }
    Write-Host ("[PREUVE] courseId={0}; POST=202; GET=200; instructorId={1}; pisteId={2}. La projection CQRS est lisible." -f `
        $created.courseId, $courseView.instructorId, $courseView.pisteId) -ForegroundColor Green

    Write-Host "`nÉTAPE 2/4 - EUREKA ET ÉQUILIBRAGE ENTRE INSTANCES" -ForegroundColor Cyan
    Write-Host '[ACTION] Envoyer des GET /api/instructors/instance à travers la Gateway.'
    Write-Host '[PREUVE À MONTRER] Deux noms d''instances différents dans les réponses.'
    Write-Host '[À EXPLIQUER] La Gateway découvre les deux instances via Eureka; Spring Cloud LoadBalancer envoie les requêtes vers chacune.'
    Write-Host '[PORTÉE DU TEST] Ce test prouve la répartition des requêtes de la Gateway vers deux instances Moniteurs.'
    Wait-PresentationStep -StepName '2/4 - Eureka et répartition de charge'
    $instanceNames = New-Object 'System.Collections.Generic.HashSet[string]'
    $deadline = [DateTime]::UtcNow.AddSeconds(30)
    while ($instanceNames.Count -lt 2 -and [DateTime]::UtcNow -lt $deadline) {
        $instanceResult = Invoke-Api -Method 'Get' -Path '/api/instructors/instance' -Body $null
        if ($instanceResult.StatusCode -eq 200) {
            $instance = $instanceResult.Content | ConvertFrom-Json
            if ($instance.instance) {
                $null = $instanceNames.Add([string]$instance.instance)
            }
        }
        Start-Sleep -Milliseconds 250
    }
    if ($instanceNames.Count -lt 2) {
        throw 'La Gateway n''a pas observé deux instances Moniteurs distinctes dans les 30 secondes.'
    }
    foreach ($instanceName in @($instanceNames | Sort-Object)) {
        Write-Host ("[RÉPONSE LOAD BALANCER] La Gateway a reçu une réponse de l'instance Moniteurs {0}." -f $instanceName) -ForegroundColor Green
    }
    Write-Host '[PREUVE] Deux instances distinctes ont répondu; Eureka les a découvertes et le Load Balancer les a utilisées.' -ForegroundColor Green
    $script:GatewayNeedsRefresh = $true
    $null = Invoke-Compose -Arguments @('up', '-d', '--scale', 'instructor-service=1', 'instructor-service') -Quiet
    Wait-ComposeServiceHealthy -Service 'instructor-service'
    Restart-GatewayForDiscovery
    $script:InstructorContainerId = (Get-ComposeContainerIds -Service 'instructor-service' | Select-Object -First 1)
    Start-Sleep -Seconds 2

    Write-Host "`nÉTAPE 3/4 - RATE LIMITER : 5 VÉRIFICATIONS PAR SECONDE" -ForegroundColor Cyan
    Write-Host '[RÈGLE CONFIGURÉE] 5 autorisations par période de 1 seconde, attente 0; limites indépendantes pour Moniteurs et Pistes.'
    Write-Host '[ACTION] Envoyer 12 créations en parallèle. Chaque création demande une vérification REST à Moniteurs et à Pistes.'
    Write-Host '[PREUVE À MONTRER] Le code HTTP de chacune des 12 demandes, avec les refus de limite en HTTP 429.'
    Write-Host '[À EXPLIQUER] Ce n''est pas une limite globale de la Gateway : Resilience4j limite chaque service de vérification.'
    Wait-PresentationStep -StepName '3/4 - limitation du débit'
    $httpClient = New-Object System.Net.Http.HttpClient
    $httpClient.Timeout = [TimeSpan]::FromSeconds(30)
    $httpClient.DefaultRequestHeaders.Add('X-API-Key', $script:Headers['X-API-Key'])
    $requests = New-Object System.Collections.ArrayList
    $burstWatch = [Diagnostics.Stopwatch]::StartNew()
    for ($index = 1; $index -le 12; $index++) {
        $burstBody = New-CourseBody -Name "Burst $runId $index" | ConvertTo-Json -Depth 8 -Compress
        $content = [System.Net.Http.StringContent]::new($burstBody, [Text.Encoding]::UTF8, 'application/json')
        $submittedAt = [DateTime]::UtcNow
        $task = $httpClient.PostAsync("$script:GatewayUrl/api/courses", $content)
        $null = $requests.Add([PSCustomObject]@{
            Index       = $index
            SubmittedAt = $submittedAt
            Task        = $task
        })
    }
    $allTasks = [System.Threading.Tasks.Task[]]@($requests | ForEach-Object { $_.Task })
    [System.Threading.Tasks.Task]::WaitAll($allTasks)
    $burstWatch.Stop()
    $burstStatuses = @($allTasks | ForEach-Object { [int]$_.Result.StatusCode })
    $accepted = @($burstStatuses | Where-Object { $_ -eq 202 }).Count
    $rateLimited = @($burstStatuses | Where-Object { $_ -eq 429 }).Count
    $unexpectedStatuses = @($burstStatuses | Where-Object { $_ -notin @(202, 429) })
    $statusSummary = @($burstStatuses | Group-Object | Sort-Object { [int]$_.Name } |
        ForEach-Object { "HTTP $($_.Name) x $($_.Count)" }) -join ', '
    $httpClient.Dispose()
    for ($index = 0; $index -lt $requests.Count; $index++) {
        $request = $requests[$index]
        $response = $allTasks[$index].Result
        Write-Host ("[RATE LIMITER] Requête {0:D2}/12 envoyée à {1} UTC : HTTP {2}." -f `
            $request.Index, $request.SubmittedAt.ToString('HH:mm:ss.fff'), [int]$response.StatusCode)
        if ([int]$response.StatusCode -notin @(202, 429)) {
            $responseBody = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
            Write-Host ("[RÉPONSE INATTENDUE] HTTP {0} : {1}" -f [int]$response.StatusCode, $responseBody) -ForegroundColor Red
        }
    }
    Write-Host ("[DURÉE DE LA RAFALE] Les 12 réponses ont été reçues en {0}s." -f `
        [Math]::Round($burstWatch.Elapsed.TotalSeconds, 3))
    Write-Host ("[RÉSULTAT RATE LIMITER] {0} acceptées (HTTP 202), {1} limitées (HTTP 429); codes observés : {2}." -f `
        $accepted, $rateLimited, $statusSummary) -ForegroundColor Cyan
    if ($unexpectedStatuses.Count -gt 0) {
        throw "Le test Rate Limiter a reçu des codes inattendus en plus de 202/429 : $statusSummary. Les réponses détaillées sont affichées ci-dessus."
    }
    if ($rateLimited -gt 0) {
        Write-Host ("[PREUVE RATE LIMITER] {0} refus HTTP 429 : le quota de 5 vérifications par seconde a été dépassé." -f $rateLimited) -ForegroundColor Green
    }
    else {
        throw "Aucun HTTP 429 n'a été observé pour le test Rate Limiter. Codes reçus : $statusSummary"
    }

    if (Get-InstructorCircuitOpen) {
        Write-Host 'Le Circuit Breaker est ouvert après la rafale; attente de sa fermeture avant le test dédié.' -ForegroundColor Yellow
        Start-Sleep -Seconds 11
        for ($probe = 1; $probe -le 3; $probe++) {
            $probeResult = Invoke-Api -Method 'Post' -Path '/api/courses' -Body (New-CourseBody -Name "Rate recovery $runId $probe")
            Assert-Status -Scenario "Sonde de récupération après rafale $probe/3" -Result $probeResult -ExpectedStatus 202
            Start-Sleep -Milliseconds 1100
        }
    }

    Write-Host "`nÉTAPE 4/4 - RETRY PUIS CIRCUIT BREAKER" -ForegroundColor Cyan
    Write-Host '[ACTION] Couper temporairement la communication avec le service Moniteurs.'
    Write-Host '[À EXPLIQUER] Retry relance l''appel en erreur; le Circuit Breaker coupe les appels après des échecs répétés.'
    Write-Host '[CONFIGURATION] Retry : jusqu''à 3 réessais après l''appel initial (4 tentatives au total), avec 500 ms entre chaque réessai.'
    Write-Host '[PREUVE RETRY EN DIRECT] Après chaque commande, le script lit les événements RETRY_ATTEMPT réellement écrits par Course dans ses logs.'
    Write-Host '[CONFIGURATION] Circuit Breaker : ouverture après au moins 5 appels et 50 % d''échecs; attente 10 s puis 3 sondes.'
    Wait-PresentationStep -StepName '4/4 - Retry et Circuit Breaker'
    $retryBefore = Get-InstructorRetryFailures
    $seenRetryEvents = New-Object 'System.Collections.Generic.HashSet[string]'
    foreach ($existingRetryEvent in (Get-InstructorRetryEvents)) {
        $null = $seenRetryEvents.Add([string]$existingRetryEvent)
    }
    $null = Invoke-Docker -Arguments @('network', 'disconnect', $script:InstructorNetwork, $script:InstructorContainerId) -Quiet
    $script:NetworkDisconnected = $true

    $failedCalls = 0
    $retryEventCount = 0
    for ($attempt = 1; $attempt -le 8; $attempt++) {
        $failureBody = New-CourseBody -Name "Failure $runId $attempt"
        $failureResult = Invoke-Api -Method 'Post' -Path '/api/courses' -Body $failureBody
        if ($failureResult.StatusCode -eq 503) {
            $failedCalls++
            Write-Host ("[OBSERVÉ] Appel logique en échec {0} : fallback HTTP 503 en {1}s" -f $failedCalls, $failureResult.ElapsedSeconds) -ForegroundColor Yellow
        }
        else {
            throw "HTTP 503 attendu pendant la coupure de Moniteurs; HTTP $($failureResult.StatusCode) reçu."
        }

        $newRetryEvents = @(Get-InstructorRetryEvents | Where-Object { $seenRetryEvents.Add([string]$_) })
        $attemptNumbers = @()
        foreach ($retryEvent in $newRetryEvents) {
            if ($retryEvent -match 'retry=(\d+) waitMs=(\d+)') {
                $attemptNumber = [int]$Matches[1]
                $waitMilliseconds = [int]$Matches[2]
                $attemptNumbers += $attemptNumber
                $retryEventCount++
                Write-Host ("[TRACE RETRY] Appel logique {0}, réessai {1}/3 après {2} ms (confirmé dans les logs Course)." -f `
                    $failedCalls, $attemptNumber, $waitMilliseconds) -ForegroundColor Yellow
                if ($waitMilliseconds -ne 500) {
                    throw "Pause Retry attendue de 500 ms, événement observé : $waitMilliseconds ms."
                }
            }
        }
        if ($attemptNumbers.Count -gt 0) {
            if (($attemptNumbers | Sort-Object -Unique) -join ',' -ne '1,2,3') {
                throw "Les logs n'ont pas confirmé les trois réessais pour le cas observé. Tentatives lues : $($attemptNumbers -join ',')."
            }
        }
        else {
            throw "Aucun événement Retry réel n'a été lu dans les logs Course pour l'appel en échec $failedCalls."
        }

        if (Get-InstructorCircuitOpen) {
            break
        }
        Start-Sleep -Milliseconds 1200
    }

    $retryAfter = Get-InstructorRetryFailures
    if ($retryAfter -le $retryBefore) {
        throw 'La métrique Retry n''a pas augmenté pendant la panne simulée.'
    }
    if ($retryEventCount -lt 3) {
        throw "Les logs n'ont pas montré les trois événements de réessai attendus. Événements observés : $retryEventCount."
    }
    Write-Host ("[PREUVE RETRY] Événements de nouvelles tentatives lus dans les logs Course : {0}; métrique failed_with_retry : {1} -> {2}." -f `
        $retryEventCount, $retryBefore, $retryAfter) -ForegroundColor Green
    Write-Host ("[COMPTEUR RETRY] appels logiques échoués après au moins une nouvelle tentative : {0} -> {1}." -f `
        $retryBefore, $retryAfter) -ForegroundColor Green
    Write-Host '[INTERPRÉTATION] Pour chaque appel en erreur, les logs montrent les réessais 1, 2 et 3, chacun précédé de 500 ms. Cela fait 4 tentatives au total : appel initial + 3 réessais.'

    if (-not (Get-InstructorCircuitOpen)) {
        throw "Le Circuit Breaker ne s'est pas ouvert après $failedCalls appels logiques en échec."
    }
    $notPermittedBefore = Get-CourseMetric -Metric 'resilience4j_circuitbreaker_not_permitted_calls_total' -Labels @{
        name = 'instructorService'
        kind = 'not_permitted'
    }
    $blockedResult = Invoke-Api -Method 'Post' -Path '/api/courses' -Body (New-CourseBody -Name "Blocked $runId")
    Assert-Status -Scenario 'Circuit ouvert : appel refusé' -Result $blockedResult -ExpectedStatus 503
    $notPermittedAfter = Get-CourseMetric -Metric 'resilience4j_circuitbreaker_not_permitted_calls_total' -Labels @{
        name = 'instructorService'
        kind = 'not_permitted'
    }
    $failureRate = Get-CourseMetric -Metric 'resilience4j_circuitbreaker_failure_rate' -Labels @{
        name = 'instructorService'
    }
    Write-Host ("[PREUVE CIRCUIT BREAKER] État OPEN; appels bloqués sans joindre Moniteurs : {0} -> {1}; taux d'échec mesuré : {2}%." -f `
        $notPermittedBefore, $notPermittedAfter, $failureRate) -ForegroundColor Green

    $null = Invoke-Docker -Arguments @(
        'network', 'connect', '--alias', 'instructor-service',
        $script:InstructorNetwork, $script:InstructorContainerId
    ) -Quiet
    $script:NetworkDisconnected = $false
    Wait-ComposeServiceHealthy -Service 'instructor-service'
    Write-Host '[RÉTABLISSEMENT] Moniteurs est reconnecté. Attente des 10 secondes avant les 3 sondes en demi-ouverture...' -ForegroundColor Yellow
    Start-Sleep -Seconds 11
    for ($probe = 1; $probe -le 3; $probe++) {
        $probeResult = Invoke-Api -Method 'Post' -Path '/api/courses' -Body (New-CourseBody -Name "Probe $runId $probe")
        Assert-Status -Scenario "Sonde de récupération du Circuit Breaker $probe/3" -Result $probeResult -ExpectedStatus 202
        Start-Sleep -Milliseconds 1100
    }
    if (Get-InstructorCircuitOpen) {
        throw 'Le Circuit Breaker est resté ouvert après les sondes de récupération réussies.'
    }
    Write-Host '[PREUVE CIRCUIT BREAKER] Les 3 sondes HTTP 202 ont refermé le circuit : état CLOSED.' -ForegroundColor Green

    Write-Host "`nBILAN DES PREUVES : REST/Feign + CQRS, répartition entre 2 instances, Rate Limiter HTTP 429, Retry, Circuit Breaker OPEN puis CLOSED." -ForegroundColor Green
    Write-Host 'Les données et événements de démonstration restent dans les volumes; aucun volume n''a été supprimé.'
}
catch {
    $demoFailure = $_
}
finally {
    Write-Host "`nREMISE EN ÉTAT - restaurer le réseau, le nombre initial d'instances et la découverte Gateway." -ForegroundColor Cyan
    try {
        Restore-NetworkAndScale
        Write-Host '[OK] Environnement restauré.' -ForegroundColor Green
    }
    catch {
        $restoreFailure = $_.Exception.Message
        Write-Host ("[ERREUR] {0}" -f $restoreFailure) -ForegroundColor Red
    }
}

if ($null -ne $demoFailure -and $null -ne $restoreFailure) {
    throw "La démonstration a échoué : $($demoFailure.Exception.Message). La remise en état a aussi échoué : $restoreFailure"
}
if ($null -ne $demoFailure) {
    throw $demoFailure.Exception
}
if ($null -ne $restoreFailure) {
    throw $restoreFailure
}
