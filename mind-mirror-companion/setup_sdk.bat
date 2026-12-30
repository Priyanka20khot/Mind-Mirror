@echo off
set "JAVA_HOME=C:\Users\PRIYANKA\AppData\Local\Java\jdk17"
set "PATH=C:\Users\PRIYANKA\AppData\Local\Java\jdk17\bin;%PATH%"

echo Accepting all Android SDK Licenses...
(for /L %%i in (1,1,50) do @echo y) | "C:\Users\PRIYANKA\AppData\Local\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat" --sdk_root="C:\Users\PRIYANKA\AppData\Local\Android\Sdk" --licenses

echo Installing SDK packages...
"C:\Users\PRIYANKA\AppData\Local\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat" --sdk_root="C:\Users\PRIYANKA\AppData\Local\Android\Sdk" "platforms;android-34" "build-tools;34.0.0" "platform-tools"
echo Android SDK Setup Completed Successfully!
