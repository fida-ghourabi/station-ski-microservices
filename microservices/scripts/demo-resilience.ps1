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
$script:InstructorContainerId = $null
$script:InstructorNetwork = $null
$script:InstructorStopped = $false
$script:InstructorPaused = $false
$script:InstructorDisconnected = $false
$script:MysqlStopped = $false

function Invoke-Compose {
    param([string[]]$Arguments)

    $previousErrorActionPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $output = & docker compose -f $script:ComposeFile @Arguments
        $exitCode = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previousErrorActionPreference
    }
    if ($exitCode -ne 0) {
        throw "Échec de docker compose $($Arguments -join ' ') : $(@($output) -join ' ')"
    }
    return $output
}

function Invoke-Docker {
    param([string[]]$Arguments)

    $previousErrorActionPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $output = & docker @Arguments
        $exitCode = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previousErrorActionPreference
    }
    if ($exitCode -ne 0) {
        throw "Échec de docker $($Arguments -join ' ') : $(@($output) -join ' ')"
    }
    return $output
}

function Get-ComposeContainerId {
    param([string]$Service)

    $id = Invoke-Compose -Arguments @('ps', '-q', $Service) | Select-Object -First 1
    if (-not $id) {
        throw "Le conteneur '$Service' est introuvable. Démarre d'abord Docker Compose."
    }
    return ([string]$id).Trim()
}

function Wait-ServiceHealthy {
    param(
        [string]$Service,
        [int]$TimeoutSeconds = 120
    )

    $id = Get-ComposeContainerId -Service $Service
    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    do {
        $health = & docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $id
        if ($LASTEXITCODE -ne 0) {
            throw "Impossible de lire l'état du conteneur '$Service'."
        }
        if (([string]$health).Trim() -eq 'healthy') {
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
        if ($response -is [System.Net.Http.HttpResponseMessage]) {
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
    Write-Host ("[OK] {0} : HTTP {1}, {2}s" -f $Scenario, $Result.StatusCode, $Result.ElapsedSeconds) -ForegroundColor Green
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

function Restore-TestServices {
    $restoreErrors = New-Object 'System.Collections.Generic.List[string]'

    if ($script:InstructorPaused) {
        try {
            $null = Invoke-Docker -Arguments @('unpause', $script:InstructorContainerId)
            $script:InstructorPaused = $false
        }
        catch {
            $restoreErrors.Add("Could not unpause instructor-service: $($_.Exception.Message)")
        }
    }
    if ($script:InstructorDisconnected) {
        try {
            $null = Invoke-Docker -Arguments @(
                'network', 'connect', '--alias', 'instructor-service',
                $script:InstructorNetwork, $script:InstructorContainerId
            )
            $script:InstructorDisconnected = $false
        }
        catch {
            $restoreErrors.Add("Could not reconnect instructor-service: $($_.Exception.Message)")
        }
    }
    if ($script:InstructorStopped) {
        try {
            $null = Invoke-Compose -Arguments @('start', 'instructor-service')
            $script:InstructorStopped = $false
        }
        catch {
            $restoreErrors.Add("Could not restart instructor-service: $($_.Exception.Message)")
        }
    }
    if ($script:MysqlStopped) {
        try {
            $null = Invoke-Compose -Arguments @('start', 'mysql')
            $script:MysqlStopped = $false
        }
        catch {
            $restoreErrors.Add("Could not restart MySQL: $($_.Exception.Message)")
        }
    }

    if ($restoreErrors.Count -gt 0) {
        throw "La remise en état automatique a échoué : $($restoreErrors -join '; ')"
    }
}

function Wait-PresentationStep {
    param([string]$StepName)

    if ($PasAPas) {
        Write-Host ("`n[PAUSE] Présente « {0} » et explique la preuve attendue." -f $StepName) -ForegroundColor Yellow
        $null = Read-Host 'Appuie sur Entrée pour lancer ce scénario (Ctrl+C pour interrompre)'
    }
}

function Invoke-PausedInstructorRequest {
    param([string]$BodyJson)

    $job = Start-Job -ArgumentList "$script:GatewayUrl/api/courses", $script:Headers, $BodyJson -ScriptBlock {
        param($Uri, $Headers, $Body)
        Add-Type -AssemblyName System.Net.Http
        $watch = [Diagnostics.Stopwatch]::StartNew()
        $status = 0
        $errorText = ''
        try {
            $response = Invoke-WebRequest -Uri $Uri -Method Post -Headers $Headers `
                -ContentType 'application/json' -Body $Body -UseBasicParsing -TimeoutSec 40
            $status = [int]$response.StatusCode
        }
        catch {
            $errorText = $_.Exception.Message
            $response = $_.Exception.Response
            if ($response -is [System.Net.Http.HttpResponseMessage]) {
                $status = [int]$response.StatusCode
            }
            elseif ($null -ne $response -and $null -ne $response.StatusCode) {
                $status = [int]$response.StatusCode
            }
        }
        $watch.Stop()
        [PSCustomObject]@{
            StatusCode     = $status
            ElapsedSeconds = [Math]::Round($watch.Elapsed.TotalSeconds, 2)
            Error          = $errorText
        }
    }

    try {
        $null = Wait-Job -Job $job -Timeout 30
        if ($job.State -eq 'Running') {
            Write-Warning 'La requête est toujours en cours après 30 s; le service sera repris avant la lecture du résultat.'
        }
    }
    finally {
        if ($script:InstructorPaused) {
            $null = Invoke-Docker -Arguments @('unpause', $script:InstructorContainerId)
            $script:InstructorPaused = $false
        }
    }

    if ($job.State -eq 'Running') {
        $null = Wait-Job -Job $job -Timeout 45
    }
    $result = Receive-Job -Job $job -Wait -AutoRemoveJob
    if ($null -eq $result) {
        throw 'La requête du test de latence n''a retourné aucun résultat.'
    }
    return $result
}

$apiKey = Get-ApiKey
$script:Headers = @{ 'X-API-Key' = $apiKey }

Write-Host "`nDÉMONSTRATION DE RÉSILIENCE - cinq scénarios" -ForegroundColor Cyan
Write-Host 'OBJECTIF : provoquer cinq situations contrôlées et comparer le résultat pendant/après chaque incident.'
Write-Host 'IMPACT : arrête, met en pause ou isole temporairement des conteneurs; le script tente de les restaurer à la fin.'
Write-Host 'DONNÉES : ajoute un moniteur, une piste et des cours de démonstration; aucun volume n''est supprimé.'
Write-Host 'MODE : ajoute -PasAPas pour expliquer chaque scénario avant de le lancer.'
Write-Host 'LECTURE : [ACTION] décrit l''opération, [PREUVE] donne le résultat réel observé.'
Write-Host "`nÉTAPE 0/5 - Vérifier le point de départ" -ForegroundColor Cyan
Wait-PresentationStep -StepName '0/5 - contrôle de départ'
foreach ($service in @('api-gateway', 'course-service', 'instructor-service', 'piste-service', 'mysql')) {
    Wait-ServiceHealthy -Service $service
}

$readCheck = Invoke-Api -Method 'Get' -Path '/api/courses' -Body $null
Assert-Status -Scenario 'Lecture des cours avant incident' -Result $readCheck -ExpectedStatus 200
Write-Host '[PREUVE] Le service est fonctionnel avant toute panne injectée.' -ForegroundColor Green

if ($Preflight) {
    Write-Host 'Précontrôle terminé : aucune panne ni aucun scénario n''a été lancé.' -ForegroundColor Cyan
    return
}

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw 'Maven est requis pour tester les réponses invalides, mais la commande mvn est introuvable.'
}

$script:InstructorContainerId = Get-ComposeContainerId -Service 'instructor-service'
$networkNames = & docker inspect --format '{{range $name, $network := .NetworkSettings.Networks}}{{$name}}{{end}}' $script:InstructorContainerId
if ($LASTEXITCODE -ne 0 -or -not $networkNames) {
    throw 'Impossible de déterminer le réseau Docker du service Moniteurs.'
}
$script:InstructorNetwork = ([string]($networkNames | Select-Object -First 1)).Trim()

$runId = Get-Date -Format 'yyyyMMddHHmmss'
$instructorResult = Invoke-Api -Method 'Post' -Path '/api/instructors' -Body @{
    fullName = "Resilience Demo $runId"
}
if ($instructorResult.StatusCode -notin @(200, 201)) {
    throw "Impossible de créer le moniteur de démonstration : HTTP $($instructorResult.StatusCode)."
}
$instructor = $instructorResult.Content | ConvertFrom-Json

$pisteResult = Invoke-Api -Method 'Post' -Path '/api/pistes' -Body @{
    name         = "Resilience Demo $runId"
    difficulty   = 'GREEN'
    lengthKm     = 3.5
    slopePercent = 12
    open         = $true
}
if ($pisteResult.StatusCode -notin @(200, 201)) {
    throw "Impossible de créer la piste de démonstration : HTTP $($pisteResult.StatusCode)."
}
$piste = $pisteResult.Content | ConvertFrom-Json
Write-Host ("[PREUVE PRÉPARATION] Références REST prêtes : instructorId={0}, pisteId={1}." -f $instructor.id, $piste.id) -ForegroundColor Green

$courseBody = @{
    name         = "Cours Demo $runId"
    level        = 1
    type         = 'INDIVIDUAL'
    support      = 'SKI'
    price        = 45.00
    instructorId = [long]$instructor.id
    pisteId      = [long]$piste.id
}
$courseBodyJson = $courseBody | ConvertTo-Json -Depth 8 -Compress

try {
    Write-Host "`nSCÉNARIO 1/5 - ARRÊT DU SERVICE MONITEURS" -ForegroundColor Cyan
    Write-Host '[ACTION] Arrêter Moniteurs, envoyer un POST de cours, redémarrer le service, puis refaire le POST.'
    Write-Host '[PREUVE ATTENDUE] HTTP 503 pendant l''arrêt; HTTP 202 après récupération Eureka/Circuit Breaker.'
    Wait-PresentationStep -StepName '1/5 - indisponibilité du service Moniteurs'
    $null = Invoke-Compose -Arguments @('stop', 'instructor-service')
    $script:InstructorStopped = $true
    try {
        Write-Host ("[REQUÊTE ENVOYÉE] POST /api/courses (instructorId={0}, pisteId={1}). Course doit vérifier Moniteurs par REST avant d'accepter." -f `
            $instructor.id, $piste.id)
        $result = Invoke-Api -Method 'Post' -Path '/api/courses' -Body $courseBody
        Assert-Status -Scenario 'Pendant l''arrêt de Moniteurs : fallback explicite' -Result $result -ExpectedStatus 503
        Write-Host ("[PREUVE INCIDENT] Moniteurs arrêté : HTTP {0} en {1}s; aucun cours n''est accepté sans validation." -f `
            $result.StatusCode, $result.ElapsedSeconds) -ForegroundColor Green
        Wait-PresentationStep -StepName '1/5 - observer la réponse 503 avant de redémarrer Moniteurs'
    }
    finally {
        $null = Invoke-Compose -Arguments @('start', 'instructor-service')
        $script:InstructorStopped = $false
        Wait-ServiceHealthy -Service 'instructor-service'
    }
    Write-Host '[RÉTABLISSEMENT] Moniteurs redémarre; attente de 90 secondes pour Eureka, son cache client et le Circuit Breaker.'
    Start-Sleep -Seconds 90
    Write-Host '[REQUÊTE DE RÉCUPÉRATION] POST /api/courses avec les mêmes références.'
    $result = Invoke-Api -Method 'Post' -Path '/api/courses' -Body $courseBody
    Assert-Status -Scenario 'Après récupération de Moniteurs : création du cours rétablie' -Result $result -ExpectedStatus 202

    Write-Host "`nSCÉNARIO 2/5 - RÉPONSE LENTE ET TIMEOUT" -ForegroundColor Cyan
    Write-Host '[ACTION] Mettre Moniteurs en pause pendant un POST; le script attend la fin des tentatives avant de reprendre le service.'
    Write-Host '[PREUVE ATTENDUE] HTTP 503 et durée mesurée supérieure à 5 s, limite de lecture Feign par tentative.'
    Write-Host '[DURÉE] Le service reste en pause jusqu''à 30 s pour laisser finir les 4 tentatives Feign et éviter qu''une reprise ne transforme le timeout en HTTP 202.'
    Wait-PresentationStep -StepName '2/5 - réponse lente'
    Write-Host ("[REQUÊTE ENVOYÉE] POST /api/courses (instructorId={0}, pisteId={1}) pendant que Moniteurs est en pause." -f `
        $instructor.id, $piste.id)
    $null = Invoke-Docker -Arguments @('pause', $script:InstructorContainerId)
    $script:InstructorPaused = $true
    $result = Invoke-PausedInstructorRequest -BodyJson $courseBodyJson
    if ($result.StatusCode -ne 503 -or $result.ElapsedSeconds -lt 5) {
        throw "Le timeout devait retourner HTTP 503 après plus de 5 s; HTTP $($result.StatusCode) reçu en $($result.ElapsedSeconds)s. $($result.Error)"
    }
    Write-Host ("[PREUVE INCIDENT] Timeout et fallback réellement observés : HTTP {0} après {1}s." -f `
        $result.StatusCode, $result.ElapsedSeconds) -ForegroundColor Green
    Wait-PresentationStep -StepName '2/5 - examiner le code 503 et la durée du timeout'
    Wait-ServiceHealthy -Service 'instructor-service'
    Start-Sleep -Seconds 12
    Write-Host '[RÉTABLISSEMENT] Moniteurs a repris; son conteneur est sain.'

    Write-Host "`nSCÉNARIO 3/5 - RÉPONSE DISTANTE INVALIDE" -ForegroundColor Cyan
    Write-Host '[ACTION] Envoyer un POST de test au contrôleur Cours; simuler une réponse Moniteurs/Pistes avec un identifiant incohérent.'
    Write-Host '[RÉPONSE INJECTÉE] Moniteurs demandé id=12, retourne id=13; Piste demandée id=7, retourne id=8.'
    Write-Host '[PREUVE ATTENDUE] MockMvc reçoit HTTP 502 dans les deux cas; aucune commande CQRS n''est envoyée.'
    Write-Host '[PORTÉE] Les réponses incorrectes sont simulées dans les tests; aucun service live ni aucune donnée Docker ne sont falsifiés.'
    Wait-PresentationStep -StepName '3/5 - réponses distantes invalides (tests automatisés)'
    Push-Location $script:ProjectRoot
    try {
        & mvn -f (Join-Path $script:ProjectRoot 'pom.xml') -pl microservices/course-service `
            '-Dtest=CourseControllerRemoteFailureTest,InstructorVerificationServiceTest,PisteVerificationServiceTest' test
        if ($LASTEXITCODE -ne 0) {
            throw 'Échec des tests de validation des réponses distantes.'
        }
    }
    finally {
        Pop-Location
    }
    Write-Host '[PREUVE HTTP] CourseControllerRemoteFailureTest envoie POST /api/courses et vérifie HTTP 502 ainsi que l''absence de commande CQRS.' -ForegroundColor Green
    Write-Host '[PREUVE RÉPONSE] InstructorVerificationServiceTest et PisteVerificationServiceTest vérifient le rejet des identifiants/champs incohérents.' -ForegroundColor Green

    Write-Host "`nSCÉNARIO 4/5 - COUPURE RÉSEAU VERS MONITEURS" -ForegroundColor Cyan
    Write-Host '[ACTION] Couper le réseau de Moniteurs, envoyer un POST, puis reconnecter le conteneur avec son alias Eureka.'
    Write-Host '[PRÉCISION] C''est une panne réseau contrôlée; aucune URL de configuration n''est modifiée ni laissée incorrecte.'
    Write-Host '[PREUVE ATTENDUE] HTTP 503 pendant la coupure; HTTP 202 après reconnexion et récupération.'
    Wait-PresentationStep -StepName '4/5 - coupure réseau Moniteurs'
    $null = Invoke-Docker -Arguments @('network', 'disconnect', $script:InstructorNetwork, $script:InstructorContainerId)
    $script:InstructorDisconnected = $true
    try {
        Write-Host ("[REQUÊTE ENVOYÉE] POST /api/courses (instructorId={0}, pisteId={1}); Course tente sa vérification REST via Eureka." -f `
            $instructor.id, $piste.id)
        $result = Invoke-Api -Method 'Post' -Path '/api/courses' -Body $courseBody
        Assert-Status -Scenario 'Pendant la coupure réseau : fallback explicite' -Result $result -ExpectedStatus 503
        Write-Host ("[PREUVE INCIDENT] Réseau coupé : HTTP {0} en {1}s." -f `
            $result.StatusCode, $result.ElapsedSeconds) -ForegroundColor Green
        Wait-PresentationStep -StepName '4/5 - observer la réponse 503 avant de reconnecter Moniteurs'
    }
    finally {
        $null = Invoke-Docker -Arguments @(
            'network', 'connect', '--alias', 'instructor-service',
            $script:InstructorNetwork, $script:InstructorContainerId
        )
        $script:InstructorDisconnected = $false
    }
    Wait-ServiceHealthy -Service 'instructor-service'
    Write-Host '[RÉTABLISSEMENT] Réseau Docker rétabli avec l''alias instructor-service.'
    Start-Sleep -Seconds 12
    Write-Host '[REQUÊTE DE RÉCUPÉRATION] POST /api/courses avec les mêmes références.'
    $result = Invoke-Api -Method 'Post' -Path '/api/courses' -Body $courseBody
    Assert-Status -Scenario 'Après reconnexion réseau : création rétablie' -Result $result -ExpectedStatus 202

    Write-Host "`nSCÉNARIO 5/5 - ARRÊT DE MYSQL" -ForegroundColor Cyan
    Write-Host '[ACTION] Arrêter MySQL, envoyer un GET des cours, redémarrer la base, puis refaire le GET.'
    Write-Host '[PREUVE ATTENDUE] HTTP 503 pendant l''arrêt; HTTP 200 après le retour de la base.'
    Wait-PresentationStep -StepName '5/5 - indisponibilité de MySQL'
    $null = Invoke-Compose -Arguments @('stop', 'mysql')
    $script:MysqlStopped = $true
    try {
        Write-Host '[REQUÊTE ENVOYÉE] GET /api/courses; la projection Course doit lire dans MySQL.'
        $result = Invoke-Api -Method 'Get' -Path '/api/courses' -Body $null
        Assert-Status -Scenario 'Pendant l''arrêt de MySQL : lecture indisponible' -Result $result -ExpectedStatus 503
        Write-Host ("[PREUVE INCIDENT] MySQL arrêté : GET HTTP {0} en {1}s." -f `
            $result.StatusCode, $result.ElapsedSeconds) -ForegroundColor Green
        Wait-PresentationStep -StepName '5/5 - observer le 503 avant de redémarrer MySQL'
    }
    finally {
        $null = Invoke-Compose -Arguments @('start', 'mysql')
        $script:MysqlStopped = $false
        Wait-ServiceHealthy -Service 'mysql' -TimeoutSeconds 180
    }
    Start-Sleep -Seconds 3
    Write-Host '[REQUÊTE DE RÉCUPÉRATION] GET /api/courses après le retour de MySQL.'
    $result = Invoke-Api -Method 'Get' -Path '/api/courses' -Body $null
    Assert-Status -Scenario 'Après redémarrage de MySQL : lecture rétablie' -Result $result -ExpectedStatus 200

    Write-Host "`nBILAN : les cinq situations ont été testées avec résultat pendant incident et après récupération." -ForegroundColor Green
    Write-Host ('Données créées pour cette exécution : instructorId={0}, pisteId={1}. Aucun volume supprimé.' -f `
        $instructor.id, $piste.id)
}
finally {
    Write-Host "`nREMISE EN ÉTAT - reprendre/reconnecter les services modifiés pendant les scénarios." -ForegroundColor Cyan
    Restore-TestServices
    Write-Host '[OK] Les services modifiés ont été restaurés.' -ForegroundColor Green
}
