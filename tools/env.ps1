$env:JAVA_HOME = 'D:\Android\jdk17'
$env:ANDROID_HOME = 'D:\Android\sdk'
$env:ANDROID_USER_HOME = 'D:\Android\user-home'
$env:GRADLE_USER_HOME = 'D:\Android\gradle-home'
$env:ELSEWHERE_SIGNING = 'D:\Android\elsewhere-key\signing.properties'
New-Item -ItemType Directory -Force $env:ANDROID_USER_HOME, $env:GRADLE_USER_HOME | Out-Null
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\cmdline-tools\latest\bin;$env:Path"
