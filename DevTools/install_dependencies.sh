DEPENDENCIES=("$@")

function is_installed() {
    REQUIRED_PKG="$1"
    PKG_OK=$(dpkg-query -W --showformat='${Status}\n' "$REQUIRED_PKG" | grep "install ok installed")
    if [ "" = "$PKG_OK" ]; then
        return 1 # 1 is false is shell, 0 is considered as positive response
    else
        return 0
    fi
}

function install_aws() {
    curl "https://awscli.amazonaws.com/awscli-exe-linux-x86_64.zip" -o "awscliv2.zip"
    unzip awscliv2.zip
    ./aws/install
    rm awscliv2.zip
}

function install_github() {
    curl -fsSL https://cli.github.com/packages/githubcli-archive-keyring.gpg | dd of=/usr/share/keyrings/githubcli-archive-keyring.gpg
    chmod go+r /usr/share/keyrings/githubcli-archive-keyring.gpg
    echo "deb [arch=$(dpkg --print-architecture) signed-by=/usr/share/keyrings/githubcli-archive-keyring.gpg] https://cli.github.com/packages stable main" | tee /etc/apt/sources.list.d/github-cli.list > /dev/null
    apt update
    apt install gh
}

function install_jq() {
    apt-get update
    echo y | apt-get install jq
}

function install_jdk() {
    add-apt-repository ppa:openjdk-r/ppa
    apt-get update
    echo y | apt install openjdk-17-jdk
}

function install_ssl() {
    apt-get update
    apt install openssl -y
}

function install_hub() {
    wget https://github.com/github/hub/releases/download/v2.14.2/hub-linux-amd64-2.14.2.tgz
    tar zvxvf hub-linux-amd64-2.14.2.tgz
    ./hub-linux-amd64-2.14.2/install
    hub --version
}

function install() {
    PKG_NAME="$1"
    case $PKG_NAME in
    aws)
      install_aws
      ;;
    gh)
      install_github
      ;;
    jq)
      install_jq
      ;;
    openjdk-17-jdk)
      install_jdk
      ;;
    openssl)
      install_ssl
      ;;
    hub)
      install_hub
      ;;
    esac
}

for i in "${DEPENDENCIES[@]}";
    do
        if is_installed "$i"; then
          echo "$i is already installed"
        else
          echo "Installing $i ...."
          install "$i"
        fi
    done
