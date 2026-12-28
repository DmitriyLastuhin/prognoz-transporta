# Минимальный smoke-тест на подключённом Android-устройстве.
# Запуск: powershell -NoProfile -ExecutionPolicy Bypass -File tools\smoke-adb.ps1
param(
    [string]$Serial = 'R5CX80SGQXR',
    [string]$AdbPath = 'D:\VibeCoding\.tools\sdk\platform-tools\adb.exe',
    [string]$Package = 'com.noillicedert.bus_unofficial_client'
)

# Windows PowerShell 5 считает informational-вывод adb pull (в stderr) ошибкой
# при Stop, поэтому переключаем режим и проверяем важные результаты сами.
$ErrorActionPreference = 'Continue'
if (-not (Test-Path -LiteralPath $AdbPath)) {
    throw "adb не найден: $AdbPath"
}

$devices = & $AdbPath devices
if ($LASTEXITCODE -ne 0 -or -not (($devices -join "`n") -match ([regex]::Escape($Serial) + '\s+device'))) {
    throw "Устройство $Serial не подключено или недоступно."
}

$accelBefore = (& $AdbPath -s $Serial shell settings get system accelerometer_rotation).Trim()
$rotationBefore = (& $AdbPath -s $Serial shell settings get system user_rotation).Trim()

try {
    & $AdbPath -s $Serial shell am force-stop $Package | Out-Null
    $launch = & $AdbPath -s $Serial shell am start -W -n "$Package/.activities.HomeActivity" 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "Не удалось запустить приложение: $($launch -join ' ')"
    }
    Start-Sleep -Seconds 1
    $topLine = (& $AdbPath -s $Serial shell dumpsys activity activities | Select-String -Pattern 'topResumedActivity' | Select-Object -First 1)
    if ($topLine -and ($topLine.ToString() -notmatch '\.activities\.HomeActivity')) {
        # Приложение может восстановить последний открытый прогноз; возвращаемся
        # на главный экран системной кнопкой «Назад».
        & $AdbPath -s $Serial shell input keyevent KEYCODE_BACK | Out-Null
        Start-Sleep -Seconds 1
    }

    $remoteXml = '/sdcard/window-smoke.xml'
    $localXml = Join-Path ([IO.Path]::GetTempPath()) 'wam-smoke-window.xml'
    & $AdbPath -s $Serial shell uiautomator dump $remoteXml 2>&1 | Out-Null
    & $AdbPath -s $Serial pull $remoteXml $localXml 2>&1 | Out-Null
    if (-not (Test-Path -LiteralPath $localXml)) {
        throw 'Не удалось получить дерево интерфейса.'
    }

    [xml]$doc = Get-Content -Raw -LiteralPath $localXml -Encoding UTF8
    $nodes = $doc.SelectNodes('//node')
    $textValues = @($nodes | ForEach-Object { $_.text } | Where-Object { $_ })
    $descValues = @($nodes | ForEach-Object { $_.'content-desc' } | Where-Object { $_ })

    $requiredText = @('Ближайшие остановки')
    foreach ($value in $requiredText) {
        if ($textValues -notcontains $value) {
            throw "В интерфейсе нет текста: $value"
        }
    }
    $requiredDesc = @('Меню', 'Открыть ближайшие остановки', 'Открыть избранные остановки')
    foreach ($value in $requiredDesc) {
        if ($descValues -notcontains $value) {
            throw "В интерфейсе нет элемента: $value"
        }
    }

    Write-Output 'SMOKE PASS: главный экран, меню и обе нижние вкладки доступны.'
}
finally {
    $accelAfter = (& $AdbPath -s $Serial shell settings get system accelerometer_rotation).Trim()
    $rotationAfter = (& $AdbPath -s $Serial shell settings get system user_rotation).Trim()
    if ($accelAfter -ne $accelBefore -or $rotationAfter -ne $rotationBefore) {
        & $AdbPath -s $Serial shell settings put system accelerometer_rotation $accelBefore | Out-Null
        & $AdbPath -s $Serial shell settings put system user_rotation $rotationBefore | Out-Null
        if ($accelBefore -eq '0') {
            & $AdbPath -s $Serial shell wm user-rotation lock $rotationBefore | Out-Null
        }
        Write-Warning 'Поворот был изменён во время smoke-теста и восстановлен.'
    }
}
