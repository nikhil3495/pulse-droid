set -eu

# Install required dependencies
bash $GITHUB_WORKSPACE/DevTools/install_dependencies.sh "openjdk-17-jdk"

cur_dir=$(cd "$(dirname "$0")"; pwd)
default_cmdline_version="10406996_latest"

case $(uname -s) in
  Linux)
    os="linux"
  ;;
  Darwin)
    os="darwin"
  ;;
  CYGWIN*|MINGW*)
    os="windows"
  ;;
  *)
    echo "!! Unsupported OS $(uname -s)"
    exit 1
  ;;
esac

export ANDROID_SDK_ROOT="$HOME/android-sdk-${os}"
echo "$ANDROID_SDK_ROOT"
echo "ANDROID_SDK_ROOT=$ANDROID_SDK_ROOT" >> $GITHUB_ENV

# todo installing cmdline tools at root level so that we don't need to install it everytime
# below check doesn't work due to that only
# Sample action run - https://github.com/Zomato/Android/runs/7055152957?check_suite_focus=true

if [ ! -f "${ANDROID_SDK_ROOT}/cmdline-tools/tools/bin/sdkmanager" ]; then
  # Download and unzip Android cmdline
  echo "Downloading Android command line tools '${default_cmdline_version}' for '${os}'"
  wget "https://dl.google.com/android/repository/commandlinetools-${os}-${default_cmdline_version}.zip"
  unzip "commandlinetools-${os}-${default_cmdline_version}.zip" -d "${ANDROID_SDK_ROOT}"
  rm "commandlinetools-${os}-${default_cmdline_version}.zip"

  # Structuring the folders - https://stackoverflow.com/a/61176718
  cd $ANDROID_SDK_ROOT
  mv "cmdline-tools" "tools" # renaming cmdline-tools folder to tools
  mkdir "cmdline-tools"
  mv "tools" "cmdline-tools" # wrapping tools into cmdline-tools
  cd ..
fi

# Add Android binaries to PATH
export PATH="$PATH:$ANDROID_SDK_ROOT/cmdline-tools/latest/bin:$ANDROID_SDK_ROOT/cmdline-tools/tools/bin"

# Update android tools and sdk
echo "Downloading packages described by ${cur_dir}/package_file.txt"
cat "${cur_dir}/package_file.txt"
( sleep 5 && while [ 1 ]; do sleep 1; echo y; done ) | sdkmanager --package_file="${cur_dir}/package_file.txt"
echo y | sdkmanager --licenses

echo "sdk.dir=$ANDROID_SDK_ROOT" > $GITHUB_WORKSPACE/local.properties