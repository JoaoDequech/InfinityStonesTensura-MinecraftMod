$env:JAVA_HOME = "C:\Users\João Dequech\OneDrive\Área de Trabalho\infinity-7.2-neoforge-1.21.1-working\work\jdk-21.0.12.1+1"
$env:GRADLE_USER_HOME = "D:\InfinityTensura\gradle-home"
& .\gradlew.bat compileJava --offline -q 2>&1
Write-Host "EXIT_CODE: $LASTEXITCODE"