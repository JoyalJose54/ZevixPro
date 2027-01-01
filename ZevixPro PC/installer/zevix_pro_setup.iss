; Zevix Pro - Windows installer (Inno Setup 6)
; Build:  flutter build windows --release
;         "C:\Program Files (x86)\Inno Setup 6\ISCC.exe" installer\zevix_pro_setup.iss
; Output: build\installer\ZevixProSetup.exe
;
; Installs the app, Start menu / desktop shortcuts, and registers Zevix Pro for every
; video and audio format so it appears in "Open with" and Settings > Default apps.
; Windows 10/11 do not let installers silently take over defaults; the user picks
; Zevix Pro once in the "How do you want to open this file?" prompt or in Default apps.
; Keep the extension lists in sync with lib/services/media_scanner_service.dart.

#define MyAppName "Zevix Pro"
#define MyAppVersion "1.1.0"
#define MyAppPublisher "Zevix"
#define MyAppExeName "zevix_pro.exe"
#define MyAppRegKey "ZevixPro"

[Setup]
AppId={{5E7989C8-8541-45BD-A2C3-A8E5C4E5E999}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} {#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={autopf}\{#MyAppName}
DisableProgramGroupPage=yes
; Install for all users when run as admin, or just for this user without admin.
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
OutputDir=..\build\installer
OutputBaseFilename=ZevixProSetup
SetupIconFile=..\windows\runner\resources\app_icon.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
UninstallDisplayName={#MyAppName}
Compression=lzma2/ultra64
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
MinVersion=10.0
ArchitecturesInstallIn64BitMode=x64compatible
ChangesAssociations=yes
CloseApplications=yes

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"
Name: "assocvideo"; Description: "Video files (mp4, mkv, avi, mov, webm and 45 more)"; GroupDescription: "Register Zevix Pro to open:"
Name: "assocaudio"; Description: "Audio files (mp3, flac, wav, m4a and more)"; GroupDescription: "Register Zevix Pro to open:"

[Files]
; zlib.dll comes with media_kit but nothing loads it, and it needs a debug runtime normal PCs lack
Source: "..\build\windows\x64\runner\Release\*"; DestDir: "{app}"; Excludes: "zlib.dll,*.lib,*.exp,*.pdb"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Registry]
; ---- File types (ProgIDs) ----
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Video"; ValueType: string; ValueName: ""; ValueData: "Zevix Pro Video"; Flags: uninsdeletekey
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Video\DefaultIcon"; ValueType: string; ValueName: ""; ValueData: "{app}\{#MyAppExeName},0"
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Video\shell\open"; ValueType: string; ValueName: "FriendlyAppName"; ValueData: "{#MyAppName}"
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Video\shell\open\command"; ValueType: string; ValueName: ""; ValueData: """{app}\{#MyAppExeName}"" ""%1"""
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Audio"; ValueType: string; ValueName: ""; ValueData: "Zevix Pro Audio"; Flags: uninsdeletekey
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Audio\DefaultIcon"; ValueType: string; ValueName: ""; ValueData: "{app}\{#MyAppExeName},0"
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Audio\shell\open"; ValueType: string; ValueName: "FriendlyAppName"; ValueData: "{#MyAppName}"
Root: HKA; Subkey: "Software\Classes\{#MyAppRegKey}.Audio\shell\open\command"; ValueType: string; ValueName: ""; ValueData: """{app}\{#MyAppExeName}"" ""%1"""

; ---- "Open with" entry for the app itself ----
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}"; ValueType: string; ValueName: "FriendlyAppName"; ValueData: "{#MyAppName}"; Flags: uninsdeletekey
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\DefaultIcon"; ValueType: string; ValueName: ""; ValueData: "{app}\{#MyAppExeName},0"
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\shell\open\command"; ValueType: string; ValueName: ""; ValueData: """{app}\{#MyAppExeName}"" ""%1"""

; ---- Settings > Default apps ----
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities"; ValueType: string; ValueName: "ApplicationName"; ValueData: "{#MyAppName}"; Flags: uninsdeletekey
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities"; ValueType: string; ValueName: "ApplicationDescription"; ValueData: "Video and music player for every format"
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities"; ValueType: string; ValueName: "ApplicationIcon"; ValueData: "{app}\{#MyAppExeName},0"
Root: HKA; Subkey: "Software\RegisteredApplications"; ValueType: string; ValueName: "{#MyAppName}"; ValueData: "Software\{#MyAppRegKey}\Capabilities"; Flags: uninsdeletevalue


; ---- Video extensions ----
Root: HKA; Subkey: "Software\Classes\.mp4\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mp4"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mp4"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.m4v\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".m4v"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".m4v"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mkv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mkv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mkv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mk3d\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mk3d"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mk3d"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.webm\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".webm"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".webm"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.avi\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".avi"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".avi"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.divx\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".divx"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".divx"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.xvid\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".xvid"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".xvid"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mov\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mov"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mov"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.qt\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".qt"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".qt"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.wmv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".wmv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".wmv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.asf\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".asf"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".asf"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.flv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".flv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".flv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.f4v\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".f4v"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".f4v"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.ts\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".ts"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".ts"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mts\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mts"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mts"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.m2ts\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".m2ts"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".m2ts"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.m2t\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".m2t"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".m2t"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.tp\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".tp"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".tp"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.trp\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".trp"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".trp"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.3gp\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".3gp"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".3gp"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.3g2\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".3g2"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".3g2"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.rm\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".rm"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".rm"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.rmvb\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".rmvb"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".rmvb"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.vob\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".vob"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".vob"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mpg\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mpg"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mpg"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mpeg\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mpeg"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mpeg"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mpe\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mpe"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mpe"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.m1v\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".m1v"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".m1v"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.m2v\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".m2v"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".m2v"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mpv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mpv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mpv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.ogv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".ogv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".ogv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.ogm\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".ogm"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".ogm"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mxf\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mxf"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mxf"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.dv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".dv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".dv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.mod\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mod"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mod"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.tod\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".tod"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".tod"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.vro\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".vro"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".vro"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.wtv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".wtv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".wtv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.dvr-ms\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".dvr-ms"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".dvr-ms"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.nut\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".nut"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".nut"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.y4m\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".y4m"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".y4m"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.h264\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".h264"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".h264"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.264\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".264"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".264"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.h265\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".h265"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".h265"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.265\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".265"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".265"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.hevc\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".hevc"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".hevc"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.avc\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".avc"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".avc"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.ivf\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".ivf"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".ivf"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\.amv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Video"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocvideo
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".amv"; ValueData: ""; Tasks: assocvideo
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".amv"; ValueData: "{#MyAppRegKey}.Video"; Tasks: assocvideo

; ---- Audio extensions ----
Root: HKA; Subkey: "Software\Classes\.mp3\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mp3"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mp3"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.flac\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".flac"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".flac"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.wav\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".wav"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".wav"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.aac\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".aac"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".aac"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.m4a\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".m4a"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".m4a"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.m4b\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".m4b"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".m4b"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.ogg\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".ogg"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".ogg"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.oga\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".oga"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".oga"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.wma\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".wma"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".wma"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.opus\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".opus"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".opus"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.alac\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".alac"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".alac"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.aiff\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".aiff"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".aiff"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.aif\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".aif"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".aif"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.ape\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".ape"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".ape"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.wv\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".wv"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".wv"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.mka\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mka"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mka"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.ac3\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".ac3"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".ac3"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.eac3\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".eac3"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".eac3"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.dts\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".dts"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".dts"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.amr\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".amr"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".amr"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.caf\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".caf"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".caf"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.tta\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".tta"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".tta"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.mpc\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mpc"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mpc"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.spx\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".spx"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".spx"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.au\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".au"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".au"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\.mp2\OpenWithProgids"; ValueType: string; ValueName: "{#MyAppRegKey}.Audio"; ValueData: ""; Flags: uninsdeletevalue; Tasks: assocaudio
Root: HKA; Subkey: "Software\Classes\Applications\{#MyAppExeName}\SupportedTypes"; ValueType: string; ValueName: ".mp2"; ValueData: ""; Tasks: assocaudio
Root: HKA; Subkey: "Software\{#MyAppRegKey}\Capabilities\FileAssociations"; ValueType: string; ValueName: ".mp2"; ValueData: "{#MyAppRegKey}.Audio"; Tasks: assocaudio

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent
