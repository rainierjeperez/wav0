# WAV0 Manager

Instalador y actualizador de WAV0 Desktop para Windows 10/11, escrito en Go.

Es una copia adaptada de [MetrolistManager](https://github.com/MetrolistGroup/MetrolistManager) (GPL-3.0), con los nombres, la carpeta de instalación (`%LOCALAPPDATA%\Programs\WAV0`), el registro (`HKCU\Software\WAV0\Desktop`) y el repositorio de versiones (`rainierjeperez/wav0`) cambiados para WAV0.

## Comandos

```text
WAV0Manager.exe install
WAV0Manager.exe update --pid <pid-de-wav0>
WAV0Manager.exe repair
WAV0Manager.exe uninstall
```

`scripts/wav0_release.ps1` compila este programa ligado a la versión que se publica; una compilación sin ligar no puede instalar nada.
