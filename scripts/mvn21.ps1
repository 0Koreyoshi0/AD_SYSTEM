# 项目内 JDK 21 包装：只在当前子进程设置 JAVA_HOME，脚本退出即失效。
# 用法： .\scripts\mvn21.ps1 -q test
$ErrorActionPreference = 'Stop'
$jdk21 = 'C:\Program Files\Java\jdk-21'
if (-not (Test-Path "$jdk21\bin\javac.exe")) { throw "未找到 JDK 21：$jdk21" }
$env:JAVA_HOME = $jdk21
$env:PATH = "$jdk21\bin;$env:PATH"
& mvn @args
exit $LASTEXITCODE