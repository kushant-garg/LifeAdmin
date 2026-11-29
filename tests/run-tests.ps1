$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$buildDir = Join-Path $env:TEMP ("lifeadmin-tests-" + [Guid]::NewGuid().ToString("N"))

try {
    New-Item -ItemType Directory -Path $buildDir | Out-Null
    $sources = @(
        (Join-Path $root "src\com\lifeadmin\Chore.java"),
        (Join-Path $root "src\com\lifeadmin\ReminderSchedule.java"),
        (Join-Path $root "src\com\lifeadmin\RecurrenceSchedule.java"),
        (Join-Path $root "tests\com\lifeadmin\LifeAdminLogicTest.java")
    )
    & javac -d $buildDir $sources
    if ($LASTEXITCODE -ne 0) { throw "Java compilation failed." }

    & java -cp $buildDir com.lifeadmin.LifeAdminLogicTest
    if ($LASTEXITCODE -ne 0) { throw "LifeAdmin logic tests failed." }
}
finally {
    if (Test-Path $buildDir) {
        Remove-Item -LiteralPath $buildDir -Recurse -Force
    }
}
