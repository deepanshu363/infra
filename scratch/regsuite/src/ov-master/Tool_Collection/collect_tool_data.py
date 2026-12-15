import os
import sys
import json
import datetime
import winreg  # Import for Windows Registry access
import config_tool_collection as config
import generate_report as report


def get_directory_contents(path):
    """
    Gets the name, full path, and last modification time for items in a given directory.
    Returns a list of dictionaries, each representing an item.
    """
    contents = []
    try:
        for item_name in os.listdir(path):
            item_path = os.path.join(path, item_name)
            try:
                # Get last modification time (mtime) and convert to readable format
                mtime_timestamp = os.path.getmtime(item_path)
                last_write_time = datetime.datetime.fromtimestamp(mtime_timestamp).isoformat()
                contents.append({
                    "Name": item_name,
                    "Path": item_path,
                    "LastWriteTime": last_write_time
                })
            except Exception as e:
                # Log error for specific item, but continue with others
                print(f"WARNING: Could not get info for '{item_path}': {e}")
    except FileNotFoundError:
        print(f"INFO: Directory '{path}' does not exist, skipping.")
    except PermissionError:
        print(f"WARNING: Permission denied for directory '{path}'. Skipping contents.")
    except Exception as e:
        print(f"ERROR: Failed to list contents of '{path}': {e}")
    return contents


def get_installed_software_from_registry():
    """
    Retrieves installed software information from the Windows Registry.
    Returns a list of dictionaries, each representing an installed application.
    This function is Windows-specific.
    """
    installed_software = []
    uninstall_key_path = r"SOFTWARE\\Wow6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall"

    try:
        with winreg.OpenKey(winreg.HKEY_LOCAL_MACHINE, uninstall_key_path) as uninstall_key:
            i = 0
            while True:
                try:
                    subkey_name = winreg.EnumKey(uninstall_key, i)
                    with winreg.OpenKey(uninstall_key, subkey_name) as app_key:
                        display_name = ""
                        display_version = ""
                        install_location = ""

                        try:
                            display_name = winreg.QueryValueEx(app_key, "DisplayName")[0]
                        except FileNotFoundError:
                            pass

                        try:
                            display_version = winreg.QueryValueEx(app_key, "DisplayVersion")[0]
                        except FileNotFoundError:
                            pass

                        try:
                            install_location = winreg.QueryValueEx(app_key, "InstallLocation")[0]
                        except FileNotFoundError:
                            pass

                        if display_name or display_version or install_location:
                            installed_software.append({
                                "DisplayName": display_name,
                                "DisplayVersion": display_version,
                                "InstallLocation": install_location
                            })
                except OSError:  # Raised when EnumKey runs out of subkeys
                    break
                i += 1
    except FileNotFoundError:
        print(f"WARNING: Registry path '{uninstall_key_path}' not found. Skipping installed software info.")
    except Exception as e:
        print(f"ERROR: Failed to retrieve installed software from registry: {e}")
    return installed_software


def main():
    report_html_file = "report.html"
    summary_json_file = "summary.json"  # Define the JSON output file
    collected_data = {}

    # Define the directories to scan based on the operating system
    current_os = sys.platform
    if current_os.startswith('win'):
        target_directories = config.TARGET_DIRECTORIES_CONFIG['win']
        os_type = 'windows'
    elif current_os.startswith('linux'):
        target_directories = config.TARGET_DIRECTORIES_CONFIG['linux']
        os_type = 'linux'
    elif current_os.startswith('darwin'):  # macOS (OSX)
        target_directories = config.TARGET_DIRECTORIES_CONFIG['darwin']
        os_type = 'darwin'
    else:
        print("INFO: Unsupported operating system detected. Defaulting to empty paths.")
        target_directories = []
        os_type = 'unknown'

    # 1. Environment Variables
    print("INFO: Getting environment variables...")
    try:
        env_vars = dict(os.environ)
        collected_data["EnvironmentVariables"] = env_vars
        print("INFO: Successfully added contents of env variables to data.")
    except Exception as e:
        print(f"ERROR: Failed to get environment variables. Error: {e}")
        sys.exit(1)

    # 2. Directory Contents
    print("INFO: Getting directory contents...")
    for directory_path in target_directories:
        try:
            print(f"INFO: Processing directory: {directory_path}")
            if os.path.exists(directory_path):
                contents = get_directory_contents(directory_path)
                collected_data[f"Contents of {directory_path}"] = contents
                print(f"INFO: Successfully added contents of {directory_path} to data.")
            else:
                print(f"INFO: Directory '{directory_path}' does not exist, skipping.")
        except Exception as e:
            print(f"ERROR: Failed to process directory {directory_path}. Error: {e}")
            sys.exit(1)

    # 3. Installed Software from Registry (Windows-specific)
    if os_type == 'windows':
        print("INFO: Retrieving installed software from Windows Registry...")
        installed_software_data = get_installed_software_from_registry()
        collected_data["Installed Software (Registry)"] = installed_software_data
        print("INFO: Successfully added Installed Software info to data.")
    else:
        print("INFO: Skipping Windows Registry scan (not a Windows system).")

    # --- Generate reports ---

    print(f"INFO: Generating HTML report: {report_html_file}...")
    report.generate_html_report(collected_data, report_html_file)

    print(f"INFO: Writing collected data to {summary_json_file}...")
    try:
        with open(summary_json_file, 'w', encoding='utf-8') as json_f:
            json.dump(collected_data, json_f, indent=4)
        print(f"INFO: Successfully wrote data to {summary_json_file}.")
    except Exception as e:
        print(f"ERROR: Failed to write data to {summary_json_file}. Error: {e}")
        sys.exit(1)


if __name__ == "__main__":
    main()
