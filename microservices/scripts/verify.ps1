$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)

Push-Location (Join-Path $root 'front')
$originalNodeOptions = $env:NODE_OPTIONS
if ([string]::IsNullOrWhiteSpace($originalNodeOptions)) {
    $env:NODE_OPTIONS = '--max-old-space-size=2048'
}
try {
    npm ci
    if ($LASTEXITCODE -ne 0) { throw "npm ci failed with exit code $LASTEXITCODE" }
    npm run test:ci
    if ($LASTEXITCODE -ne 0) { throw "Angular tests failed with exit code $LASTEXITCODE" }
    npm run build
    if ($LASTEXITCODE -ne 0) { throw "Angular build failed with exit code $LASTEXITCODE" }
}
finally {
    if ([string]::IsNullOrWhiteSpace($originalNodeOptions)) {
        Remove-Item Env:NODE_OPTIONS -ErrorAction SilentlyContinue
    }
    else {
        $env:NODE_OPTIONS = $originalNodeOptions
    }
    Pop-Location
}

Push-Location $root
try {
    mvn -B verify
    if ($LASTEXITCODE -ne 0) { throw "Maven verification failed with exit code $LASTEXITCODE" }
}
finally {
    Pop-Location
}
