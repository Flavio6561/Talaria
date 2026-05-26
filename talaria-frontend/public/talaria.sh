#!/bin/bash

cd ~ || exit
mkdir -p ~/.TalariaHome
cd ~/.TalariaHome || exit

command -v wget >/dev/null 2>&1 || {
    echo "wget is not installed" >&2
    exit 1
}

cat << 'ENDOFFILE' > ~/.TalariaHome/setup_env_bash.sh
#!/bin/bash
set -e

REAL_HOME="${REAL_HOME:-$HOME}"
TALARIA_HOME="$REAL_HOME/.TalariaHome"

DB_DIR="$TALARIA_HOME/database"
NODE_DIR="$TALARIA_HOME/node"
JAVA_DIR="$TALARIA_HOME/java"
MARIADB_DIR="$TALARIA_HOME/mariadb"
TMUX_DIR="$TALARIA_HOME/bin"
REPO_DIR="$TALARIA_HOME/Talaria"

delete_all() {
    echo "Deleting all environment directories"
    rm -rf "$DB_DIR" "$NODE_DIR" "$JAVA_DIR" "$MARIADB_DIR" "$TMUX_DIR" "$REPO_DIR"
    echo "Done"
}

install_tmux() {
    echo "Downloading Portable Tmux"
    mkdir -p "$TMUX_DIR"
    if [ ! -f "$TMUX_DIR/tmux" ]; then
        wget -q --show-progress "https://github.com/tmux/tmux-builds/releases/download/v3.6a/tmux-3.6a-linux-x86_64.tar.gz" -O "$TALARIA_HOME/tmux.tar.gz"

        tar -xzf "$TALARIA_HOME/tmux.tar.gz" -C "$TMUX_DIR"

        rm "$TALARIA_HOME/tmux.tar.gz"
        chmod +x "$TMUX_DIR/tmux"
        echo "Tmux installed"
    fi
}

install_java() {
    echo "Downloading Portable Java (26.0.1)"
    mkdir -p "$JAVA_DIR"
    JAVA_URL="https://download.oracle.com/java/26/archive/jdk-26.0.1_linux-x64_bin.tar.gz"

    if [ ! -s "$TALARIA_HOME/.java.tar.gz" ]; then
        wget -q --show-progress "$JAVA_URL" -O "$TALARIA_HOME/.java.tar.gz"
    fi
    tar -xzf "$TALARIA_HOME/.java.tar.gz" -C "$JAVA_DIR" --strip-components=1
    echo "Java installed"
}

install_node() {
    echo "Downloading Node.js (25.9.0)"
    mkdir -p "$NODE_DIR"
    NODE_VERSION="v25.9.0"
    NODE_URL="https://nodejs.org/dist/${NODE_VERSION}/node-${NODE_VERSION}-linux-x64.tar.xz"

    if [ ! -s "$TALARIA_HOME/.node.tar.xz" ]; then
        wget -q --show-progress "$NODE_URL" -O "$TALARIA_HOME/.node.tar.xz"
    fi
    tar -xf "$TALARIA_HOME/.node.tar.xz" -C "$NODE_DIR" --strip-components=1
    echo "Node.js installed"
}

install_database() {
    echo "Downloading Portable MariaDB (12.2.2)"
    mkdir -p "$MARIADB_DIR" "$DB_DIR"
    MARIADB_URL="https://archive.mariadb.org/mariadb-12.2.2/bintar-linux-systemd-x86_64/mariadb-12.2.2-linux-systemd-x86_64.tar.gz"

    if [ ! -s "$TALARIA_HOME/.mariadb.tar.gz" ]; then
        wget -q --show-progress "$MARIADB_URL" -O "$TALARIA_HOME/.mariadb.tar.gz"
    fi
    tar -xzf "$TALARIA_HOME/.mariadb.tar.gz" -C "$MARIADB_DIR" --strip-components=1

    echo "Writing configuration files..."
cat <<SQL > "$DB_DIR/init.sql"
CREATE USER IF NOT EXISTS 'talaria'@'localhost' IDENTIFIED BY '';
GRANT ALL PRIVILEGES ON *.* TO 'talaria'@'localhost' WITH GRANT OPTION;
FLUSH PRIVILEGES;
SQL

cat <<MYCNF > "$DB_DIR/my.cnf"
[mysqld]
port = 60069
bind-address = 127.0.0.1
datadir = $DB_DIR/mariadb_data
socket = $DB_DIR/mariadb.sock
log_error = $DB_DIR/error.log
pid_file = $DB_DIR/mariadb.pid
tmpdir = $DB_DIR
init-file = $DB_DIR/init.sql

[client]
port = 60069
socket = $DB_DIR/mariadb.sock
MYCNF
    echo "MariaDB installed and configured"
}

init_database() {
    if [ -d "$MARIADB_DIR" ] && [ -d "$DB_DIR" ]; then
        echo "Initializing database tables..."
        "$MARIADB_DIR/scripts/mariadb-install-db" --defaults-file="$DB_DIR/my.cnf" --basedir="$MARIADB_DIR" --datadir="$DB_DIR/mariadb_data"
        echo "Database initialized"
    else
        echo "MariaDB is not installed"
    fi
}

clone_repo() {
    echo "Cloning Talaria repository"
    if [ -d "$REPO_DIR" ]; then
        echo "Repository already exists at $REPO_DIR"
    else
        timeout 10s git clone "http://10.59.1.50:12345/FioravantiFlavio/Talaria" "$REPO_DIR" || \
        timeout 10s git clone "http://2.47.38.54:12345/FioravantiFlavio/Talaria" "$REPO_DIR" || \
        echo "Error: All cloning attempts failed or timed out."
    fi
}

generate_configs() {
    echo "Generating environment configurations"

    cat << 'BASHRC' > "$TALARIA_HOME/.bashrc"
# === TALARIA ENV ===
export PATH="$HOME/bin:$HOME/java/bin:$HOME/node/bin:$HOME/mariadb/bin:$PATH"

alias cl="clear"
alias thelp="source ~/.bashrc"
alias db-start="$HOME/mariadb/bin/mariadbd --defaults-file=$HOME/database/my.cnf &"
alias db-stop="$HOME/mariadb/bin/mariadb-admin --defaults-file=$HOME/database/my.cnf -u talaria shutdown"
alias db-cli="$HOME/mariadb/bin/mariadb --defaults-file=$HOME/database/my.cnf -u talaria"
alias db-logs="tail -n 30 $HOME/database/error.log"

alias java="$HOME/java/bin/java"
alias javac="$HOME/java/bin/javac"
alias compile='javac -cp "lib/*" -d out $(find src/main/java -name "*.java")'
alias compileweb="npm install"
alias node="$HOME/node/bin/node"
alias npm="$HOME/node/bin/npm"

alias dbinit='java -cp "lib/*:out" main.java.org.talaria.database.DatabaseManager'
alias runapi='java -cp "lib/*:out" main.java.org.talaria.frontend_api.WebApiServer'
alias hostweb="npm run talaria"

alias frontend="source $HOME/.start_frontend.sh"
alias backend="source $HOME/.start_backend.sh"
alias tm-kill="tmux -S $HOME/.tmux_socket kill-session"
alias tconfig="bash $REAL_HOME/.TalariaHome/setup_env_bash.sh"

export PS1="\[\e[32m\](Talaria)\[\e[0m\] \w $ "

# --- HELP ---
echo -e "=================================================="
echo -e "   Talaria                                        "
echo -e "=================================================="
echo -e " Database"
echo -e "  db-start       - Start MariaDB"
echo -e "  db-stop        - Stop MariaDB"
echo -e "  db-cli         - MariaDB console"
echo -e "  db-logs        - View database error logs"
echo -e " Backend/API"
echo -e "  compile        - Compile Java backend"
echo -e "  dbinit         - Run DatabaseManager"
echo -e "  runapi         - Run WebApiServer"
echo -e " Frontend"
echo -e "  compileweb     - Compile frontend"
echo -e "  hostweb        - Start frontend"
echo -e " Tmux"
echo -e "  frontend       - Start frontend in tmux"
echo -e "  backend        - Start Java backend in tmux"
echo -e "  tm-kill        - Kill tmux sessions"
echo -e " Misc"
echo -e "  cl             - Clear screen"
echo -e "  tconfig        - Open config script"
echo -e "  thelp          - See this menu"
echo -e ""
echo -e " Update from GitLab repository (restart processes and re-compile)"
echo -e "  cd Talaria && git fetch --all && git reset --hard origin/master"
echo -e "=================================================="
BASHRC

cat << 'EOF' > "$TALARIA_HOME/.start_frontend.sh"
#!/bin/bash
tmux -S "$HOME/.tmux_socket" -f "$HOME/.tmux.conf" new-session -A -s frontend -c "$HOME/Talaria/talaria-frontend/"
EOF

cat << 'EOF' > "$TALARIA_HOME/.start_backend.sh"
#!/bin/bash
tmux -S "$HOME/.tmux_socket" -f "$HOME/.tmux.conf" new-session -A -s backend -c "$HOME/Talaria/talaria-backend/"
EOF

cat << EOF > "$TALARIA_HOME/.tmux.conf"
set-environment -g HOME "$TALARIA_HOME"
set-option -g default-command "export HOME='$TALARIA_HOME'; exec bash"
EOF

chmod +x "$TALARIA_HOME/.start_frontend.sh" "$TALARIA_HOME/.start_backend.sh"

cat << LAUNCHER > "$TALARIA_HOME/start_talaria.sh"
#!/bin/bash
export REAL_HOME="\$HOME"
export HOME="$TALARIA_HOME"
cd "\$HOME"
exec bash --rcfile "$TALARIA_HOME/.bashrc"
LAUNCHER

chmod +x "$TALARIA_HOME/start_talaria.sh"

ORIG_BASHRC="$REAL_HOME/.originalbashrc"
REAL_BASHRC="$REAL_HOME/.bashrc"
RECOVER_SCRIPT="$REAL_HOME/.recover_bashrc.sh"

if [[ -f "$ORIG_BASHRC" && -f "$RECOVER_SCRIPT" ]]; then
    echo "Backup already exists at $ORIG_BASHRC - going back to original version and adding aliases"
    bash "$REAL_HOME/.recover_bashrc.sh"
else
    echo "Creating backup of current host .bashrc..."
    cp "$REAL_BASHRC" "$ORIG_BASHRC"
fi

echo "Adding host aliases to $REAL_BASHRC..."
cat << 'EEOOFF' >> "$REAL_BASHRC"

alias recover="source $HOME/.recover_bashrc.sh"
alias talaria="bash ~/.TalariaHome/start_talaria.sh"
alias cl="clear"
EEOOFF

cat << EOF > "$RECOVER_SCRIPT"
#!/bin/bash
SOURCE_FILE="${ORIG_BASHRC}"
TARGET_FILE="${REAL_BASHRC}"

if [ -f "\$SOURCE_FILE" ]; then
    cp "\$SOURCE_FILE" "\$TARGET_FILE"
    source "\$TARGET_FILE"
fi
EOF
    chmod +x "$RECOVER_SCRIPT"
    echo "Configs generated successfully."
}

install_all() {
    install_tmux
    install_java
    install_node
    install_database
    generate_configs
    echo "Finished all installations"
}

complete_install() {
    delete_all
    install_tmux
    install_java
    install_node
    install_database
    init_database
    clone_repo
    generate_configs

    export PATH="$NODE_DIR/bin:$JAVA_DIR/bin:$PATH"

    if [ -d "$REPO_DIR/talaria-frontend" ]; then
        cd "$REPO_DIR/talaria-frontend"
        npm install
    fi

    if [ -d "$REPO_DIR/talaria-backend" ]; then
        cd "$REPO_DIR/talaria-backend"
        mkdir -p out
        if [ -n "$(find src/main/java -name '*.java' 2>/dev/null)" ]; then
            javac -cp "lib/*" -d out $(find src/main/java -name "*.java")
        else
            echo "No Java source files found, skipping compilation"
        fi
    fi
    echo "Configured full environment"
}

while true; do
    echo ""
    echo "=================================="
    echo " Talaria config manager           "
    echo "=================================="
    echo " [1]  Delete all directories"
    echo " [2]  Delete database dir"
    echo " [3]  Delete Java dir"
    echo " [4]  Delete Node.js dir"
    echo " [5]  Delete bin (tmux) dir"
    echo " [6]  Delete repository folder"
    echo "----------------------------------"
    echo " [7]  Install all portable programs (& configs)"
    echo " [8]  Install Java"
    echo " [9]  Install Node.js"
    echo " [10] Install Tmux"
    echo " [11] Install MariaDB"
    echo " [12] Initialize database tables"
    echo " [13] Clone repository"
    echo " [14] Generate configurations (.bashrc, etc.)"
    echo " [15] Complete installation"
    echo "----------------------------------"
    echo " [0]  Exit to Talaria"
    echo " [-1]  Exit"
    echo "=================================="

    read -r -p "Choose an option: " choice
    echo ""

    case $choice in
        1) delete_all ;;
        2) rm -rf "$DB_DIR" "$MARIADB_DIR"; echo "Database deleted" ;;
        3) rm -rf "$JAVA_DIR"; echo "Java deleted" ;;
        4) rm -rf "$NODE_DIR"; echo "Node.js deleted" ;;
        5) rm -rf "$TMUX_DIR"; echo "Bin/Tmux deleted" ;;
        6) rm -rf "$REPO_DIR"; echo "Repository deleted" ;;
        7) install_all ;;
        8) install_java ;;
        9) install_node ;;
        10) install_tmux ;;
        11) install_database ;;
        12) init_database ;;
        13) clone_repo ;;
        14) generate_configs ;;
        15) complete_install ;;
        0) bash "$TALARIA_HOME/start_talaria.sh" ;;
        -1) echo "Exiting..."; break ;;
        *) echo "Invalid option. Please choose a number between 0 and 15" ;;
    esac
done

ENDOFFILE

chmod +x ~/.TalariaHome/setup_env_bash.sh
read -r -p "Press enter to run Talaria install manager"
bash ~/.TalariaHome/setup_env_bash.sh