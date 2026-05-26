# powershell -NoProfile -ExecutionPolicy Bypass -Command "[System.Net.ServicePointManager]::ServerCertificateValidationCallback = {$true}; $web=New-Object System.Net.WebClient; iex $web.DownloadString('https://vm.polofermigiorgi.it:60670/talaria.ps1')"

$ErrorActionPreference = "Continue"

$REAL_HOME = $env:USERPROFILE
$TALARIA_HOME = Join-Path $REAL_HOME ".TalariaHome"
New-Item -Path "$TALARIA_HOME" -ItemType Directory -Force

$scriptPath = $PSCommandPath
if (-not $scriptPath)
{
    $scriptPath = $MyInvocation.MyCommand.Path
}

if ($scriptPath -and ($scriptPath -ne "$TALARIA_HOME\setup_env.ps1"))
{
    Copy-Item -Path $scriptPath -Destination "$TALARIA_HOME\setup_env.ps1" -Force
}

if (-not (Test-Path $TALARIA_HOME))
{
    New-Item -ItemType Directory -Path $TALARIA_HOME -Force | Out-Null
}
Set-Location $TALARIA_HOME

$DB_DIR = Join-Path $TALARIA_HOME "database"
$NODE_DIR = Join-Path $TALARIA_HOME "node"
$JAVA_DIR = Join-Path $TALARIA_HOME "java"
$MARIADB_DIR = Join-Path $TALARIA_HOME "mariadb"
$GIT_DIR = Join-Path $TALARIA_HOME "git"
$REPO_DIR = Join-Path $TALARIA_HOME "Talaria"

$JAVA_VER = "jdk-26.0.1"
$NODE_VER = "node-v25.9.0-win-x64"
$MARIADB_VER = "mariadb-12.2.2-winx64"
$GIT_VER = "2.54.0"

function delete_all
{
    Write-Host "Deleting all environment directories"
    Remove-Item -Recurse -Force "$DB_DIR", "$NODE_DIR", "$JAVA_DIR", "$MARIADB_DIR", "$GIT_DIR", "$REPO_DIR" -ErrorAction SilentlyContinue
    Write-Host "Done"
}

function install_java
{
    Write-Host "Downloading Portable Java (26.0.1)"
    if (-not (Test-Path $JAVA_DIR))
    {
        New-Item -ItemType Directory -Path $JAVA_DIR -Force | Out-Null
    }
    $url = "https://download.oracle.com/java/26/archive/jdk-26.0.1_windows-x64_bin.zip"
    $zip = Join-Path $TALARIA_HOME ".java.zip"

    if (-not (Test-Path $zip) -or (Get-Item $zip).Length -eq 0)
    {
        Invoke-WebRequest -Uri $url -OutFile $zip
    }
    Write-Host "Extracting Java"
    tar.exe -xf $zip -C $JAVA_DIR
    Write-Host "Java installed"
}

function install_node
{
    Write-Host "Downloading Node.js (25.9.0)"
    if (-not (Test-Path $NODE_DIR))
    {
        New-Item -ItemType Directory -Path $NODE_DIR -Force | Out-Null
    }
    $url = "https://nodejs.org/dist/v25.9.0/node-v25.9.0-win-x64.zip"
    $zip = Join-Path $TALARIA_HOME ".node.zip"

    if (-not (Test-Path $zip) -or (Get-Item $zip).Length -eq 0)
    {
        Invoke-WebRequest -Uri $url -OutFile $zip
    }
    Write-Host "Extracting Node.js"
    tar.exe -xf $zip -C $NODE_DIR
    Write-Host "Node.js installed"
}

function install_database
{
    Write-Host "Downloading Portable MariaDB (12.2.2)"
    if (-not (Test-Path $MARIADB_DIR))
    {
        New-Item -ItemType Directory -Path $MARIADB_DIR -Force | Out-Null
    }
    if (-not (Test-Path $DB_DIR))
    {
        New-Item -ItemType Directory -Path $DB_DIR -Force | Out-Null
    }

    $url = "https://archive.mariadb.org/mariadb-12.2.2/winx64-packages/mariadb-12.2.2-winx64.zip"
    $zip = Join-Path $TALARIA_HOME ".mariadb.zip"

    if (-not (Test-Path $zip) -or (Get-Item $zip).Length -eq 0)
    {
        Invoke-WebRequest -Uri $url -OutFile $zip
    }
    Write-Host "Extracting MariaDB"
    tar.exe -xf $zip -C $MARIADB_DIR

    Write-Host "Writing configuration files"

    $dbDirUnix = $DB_DIR.Replace('\', '/')

    $initSql = @"
CREATE USER IF NOT EXISTS 'talaria'@'localhost' IDENTIFIED BY '';
GRANT ALL PRIVILEGES ON *.* TO 'talaria'@'localhost' WITH GRANT OPTION;
FLUSH PRIVILEGES;
"@
    Set-Content -Path "$DB_DIR\init.sql" -Value $initSql -Encoding Ascii

    $myIni = @"
[mysqld]
port = 60069
bind-address = 127.0.0.1
datadir = $dbDirUnix/mariadb_data
log_error = $dbDirUnix/error.log
init-file = $dbDirUnix/init.sql

[client]
port = 60069
"@
    Set-Content -Path "$DB_DIR\my.ini" -Value $myIni -Encoding Ascii
    Write-Host "MariaDB installed and configured"
}

function install_git
{
    Write-Host "Downloading Portable Git ($GIT_VER)"
    if (-not (Test-Path $GIT_DIR))
    {
        New-Item -ItemType Directory -Path $GIT_DIR -Force | Out-Null
    }

    $url = "https://github.com/git-for-windows/git/releases/download/v$GIT_VER.windows.1/MinGit-$GIT_VER-64-bit.zip"
    $zip = Join-Path $TALARIA_HOME ".git.zip"

    if (-not (Test-Path $zip) -or (Get-Item $zip).Length -eq 0)
    {
        Invoke-WebRequest -Uri $url -OutFile $zip
    }
    Write-Host "Extracting Git"
    tar.exe -xf $zip -C $GIT_DIR
    Write-Host "Git installed"
}

function init_database
{
    if ((Test-Path $MARIADB_DIR) -and (Test-Path $DB_DIR))
    {
        Write-Host "Initializing database tables"
        & "$MARIADB_DIR\$MARIADB_VER\bin\mysql_install_db.exe" --datadir="$DB_DIR\mariadb_data"
        Write-Host "Database initialized"
    }
    else
    {
        Write-Host "MariaDB is not installed"
    }
}

function clone_repo
{
    Write-Host "Cloning Talaria repository"

    $env:PATH = "$GIT_DIR\cmd;" + $env:PATH

    if (Test-Path $REPO_DIR)
    {
        Write-Host "Repository already exists at $REPO_DIR"
    }
    else
    {
        git clone "http://vm.polofermigiorgi.it:12345/FioravantiFlavio/Talaria" "$REPO_DIR"
    }
}

function generate_configs
{
    Write-Host "Generating environment configurations"

    $profilePath = Join-Path $TALARIA_HOME "TalariaProfile.ps1"

    $profileContent = @"
# === TALARIA ENV ===
`$env:PATH = "$GIT_DIR\cmd;$JAVA_DIR\$JAVA_VER\bin;$NODE_DIR\$NODE_VER;$MARIADB_DIR\$MARIADB_VER\bin;" + `$env:PATH

function cl { Clear-Host }
function thelp { . "$profilePath" }

function db-start {
    Start-Process -NoNewWindow -FilePath "$MARIADB_DIR\$MARIADB_VER\bin\mariadbd.exe" -ArgumentList '"--defaults-file=$DB_DIR\my.ini"'
}
function db-stop { & "$MARIADB_DIR\$MARIADB_VER\bin\mariadb-admin.exe" --defaults-file="$DB_DIR\my.ini" -u talaria --port=60069 shutdown }
function db-cli { & "$MARIADB_DIR\$MARIADB_VER\bin\mariadb.exe" --defaults-file="$DB_DIR\my.ini" -u talaria --port=60069 }
function db-logs { Get-Content "$DB_DIR\error.log" -Tail 30 }

function compile {
    if (Test-Path "src\main\java") {
        `$files = Get-ChildItem -Path "src\main\java" -Filter "*.java" -Recurse | Select-Object -ExpandProperty FullName
        Set-Content -Path sources.txt -Value `$files -Encoding Ascii
        & javac -cp "lib/*" -d out "@sources.txt"
        Remove-Item sources.txt
    } else { Write-Host "No Java source files found." }
}
function compileweb { & npm install }

function dbinit { & java -cp "lib/*;out" main.java.org.talaria.database.DatabaseManager }
function runapi { & java -cp "lib/*;out" main.java.org.talaria.frontend_api.WebApiServer }
function hostweb { & npm run talaria }

function frontend { Start-Process powershell -ArgumentList "-NoExit", "-Command", ". '$profilePath'; [System.Console]::Title = 'Frontend'; cd '$REPO_DIR\talaria-frontend'" }
function backend { Start-Process powershell -ArgumentList "-NoExit", "-Command", ". '$profilePath'; [System.Console]::Title = 'Backend'; cd '$REPO_DIR\talaria-backend'" }
function tm-kill { Write-Host "Kill command not needed on Windows. Just close your spawned terminal windows." -ForegroundColor Yellow }
function tconfig { & "$TALARIA_HOME\setup_env.ps1" }

function prompt {
    Write-Host "(Talaria) " -ForegroundColor Green -NoNewline
    Write-Host "`$((Get-Location).Path) `$ " -NoNewline
    return " "
}

Clear-Host
Write-Host "================================="
Write-Host "   Talaria                       "
Write-Host "================================="
Write-Host " Database"
Write-Host "  db-start       - Start MariaDB"
Write-Host "  db-stop        - Stop MariaDB"
Write-Host "  db-cli         - MariaDB console"
Write-Host "  db-logs        - View database error logs"
Write-Host " Backend/API"
Write-Host "  compile        - Compile Java backend"
Write-Host "  dbinit         - Run DatabaseManager"
Write-Host "  runapi         - Run WebApiServer"
Write-Host " Frontend"
Write-Host "  compileweb     - Compile frontend"
Write-Host "  hostweb        - Start frontend"
Write-Host " Window spawners"
Write-Host "  frontend       - Start frontend in new window"
Write-Host "  backend        - Start Java backend in new window"
Write-Host " Misc"
Write-Host "  cl             - Clear screen"
Write-Host "  tconfig        - Open config script"
Write-Host "  thelp          - See this menu"
Write-Host ""
Write-Host " Update from GitLab repository (restart processes and re-compile)"
Write-Host "  cd Talaria && git fetch --all && git reset --hard origin/master"
Write-Host "================================="
"@
    Set-Content -Path $profilePath -Value $profileContent

    $launcherContent = @"
powershell.exe -NoExit -ExecutionPolicy Bypass -NoProfile -Command ". '$profilePath'"
"@
    Set-Content -Path "$TALARIA_HOME\start_talaria.ps1" -Value $launcherContent

    $hostProfile = $PROFILE
    $origProfile = "$hostProfile.backup"
    $recoverScript = Join-Path $REAL_HOME ".recover_profile.ps1"

    if (-not (Test-Path (Split-Path $hostProfile)))
    {
        New-Item -ItemType Directory -Path (Split-Path $hostProfile) -Force | Out-Null
    }

    if ((Test-Path $origProfile) -and (Test-Path $recoverScript))
    {
        Write-Host "Backup already exists at $origProfile - going back to original version and adding aliases"
        & $recoverScript
    }
    elseif (Test-Path $hostProfile)
    {
        Write-Host "Creating backup of current host profile..."
        Copy-Item $hostProfile $origProfile
    }
    else
    {
        New-Item -ItemType File -Path $origProfile -Force | Out-Null
    }

    Write-Host "Adding host aliases to $hostProfile..."
    $hostAliases = @"

function recover { . "$recoverScript" }
function talaria { & "$TALARIA_HOME\start_talaria.ps1" }
function cl { Clear-Host }
"@
    Add-Content -Path $hostProfile -Value $hostAliases

    $recoverContent = @"
if (Test-Path "$origProfile") {
    Copy-Item "$origProfile" "$hostProfile" -Force
    . "$hostProfile"
}
"@
    Set-Content -Path $recoverScript -Value $recoverContent

    Write-Host "Configs generated successfully"
}

function install_all
{
    install_java
    install_node
    install_database
    install_git
    generate_configs
    Write-Host "Finished all installations"
}

function complete_install
{
    delete_all
    install_java
    install_node
    install_database
    install_git
    init_database
    clone_repo
    generate_configs

    Write-Host "Installing frontend dependencies"
    if (Test-Path "$REPO_DIR\talaria-frontend")
    {
        Set-Location "$REPO_DIR\talaria-frontend"
        & "$NODE_DIR\$NODE_VER\npm.cmd" install
    }

    Write-Host "Compiling Java backend"
    if (Test-Path "$REPO_DIR\talaria-backend")
    {
        Set-Location "$REPO_DIR\talaria-backend"
        if (-not (Test-Path "out"))
        {
            New-Item -ItemType Directory -Path "out" | Out-Null
        }

        if (Test-Path "src\main\java")
        {
            $files = Get-ChildItem -Path "src\main\java" -Filter "*.java" -Recurse | Select-Object -ExpandProperty FullName
            Set-Content -Path sources.txt -Value $files -Encoding Ascii
            & "$JAVA_DIR\$JAVA_VER\bin\javac.exe" -cp "lib/*" -d out "@sources.txt"
            Remove-Item sources.txt
        }
        else
        {
            Write-Host "No Java source files found, skipping compilation"
        }
    }
    Write-Host "Configured full environment"
    Set-Location $TALARIA_HOME
}

do
{
    Write-Host ""
    Write-Host "=================================="
    Write-Host " Talaria config manager"
    Write-Host "=================================="
    Write-Host " [1]  Delete all directories"
    Write-Host " [2]  Delete database dir"
    Write-Host " [3]  Delete Java dir"
    Write-Host " [4]  Delete Node.js dir"
    Write-Host " [5]  Delete Git dir"
    Write-Host " [6]  Delete repository folder"
    Write-Host "----------------------------------"
    Write-Host " [7]  Install all portable programs (& configs)"
    Write-Host " [8]  Install Java"
    Write-Host " [9]  Install Node.js"
    Write-Host " [10] Install Git"
    Write-Host " [11] Install MariaDB"
    Write-Host " [12] Initialize database tables"
    Write-Host " [13] Clone repository"
    Write-Host " [14] Generate configurations (Profile, etc.)"
    Write-Host " [15] Complete installation"
    Write-Host "----------------------------------"
    Write-Host " [0]  Exit to Talaria"
    Write-Host " [-1] Exit"
    Write-Host "=================================="

    $choice = Read-Host "Choose an option"
    Write-Host ""

    switch ($choice)
    {
        "1" {
            delete_all
        }
        "2" {
            Remove-Item -Recurse -Force "$DB_DIR", "$MARIADB_DIR" -ErrorAction SilentlyContinue; Write-Host "Database deleted"
        }
        "3" {
            Remove-Item -Recurse -Force "$JAVA_DIR" -ErrorAction SilentlyContinue; Write-Host "Java deleted"
        }
        "4" {
            Remove-Item -Recurse -Force "$NODE_DIR" -ErrorAction SilentlyContinue; Write-Host "Node.js deleted"
        }
        "5" {
            Remove-Item -Recurse -Force "$GIT_DIR" -ErrorAction SilentlyContinue; Write-Host "Git deleted"
        }
        "6" {
            Remove-Item -Recurse -Force "$REPO_DIR" -ErrorAction SilentlyContinue; Write-Host "Repository deleted"
        }
        "7" {
            install_all
        }
        "8" {
            install_java
        }
        "9" {
            install_node
        }
        "10" {
            install_git
        }
        "11" {
            install_database
        }
        "12" {
            init_database
        }
        "13" {
            clone_repo
        }
        "14" {
            generate_configs
        }
        "15" {
            complete_install
        }
        "0" {
            if (Test-Path "$TALARIA_HOME\start_talaria.ps1")
            {
                & "$TALARIA_HOME\start_talaria.ps1"
            }
            else
            {
                Write-Host "Please generate configs first."
            }
        }
        "-1" {
            Write-Host "Exiting..."; break
        }
        default {
            Write-Host "Invalid option. Please choose a valid number."
        }
    }
} while ($choice -ne "-1")