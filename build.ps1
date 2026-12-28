$env:JAVA_HOME = 'C:\rea-apk\tools\jdk17'
& 'C:\rea-apk\tools\gradle-8.11.1\bin\gradle.bat' assembleRelease --no-daemon --console=plain
if ($LASTEXITCODE -eq 0) {
    Copy-Item 'app\build\outputs\apk\release\app-release.apk' 'CallGuard-v1.0.12.apk' -Force
    Write-Host "Built: CallGuard-v1.0.12.apk"
}
