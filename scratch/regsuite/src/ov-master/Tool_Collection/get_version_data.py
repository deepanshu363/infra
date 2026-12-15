import os
import sys
import json
import datetime
import io  # Import the io module

# Conditionally import winreg only on Windows
if sys.platform.startswith('win'):
    import winreg
else:
    winreg = None  # Define winreg as None for non-Windows platforms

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
                # Replaced f-string with .format()
                print("WARNING: Could not get info for '{0}': {1}".format(item_path, e))
    except FileNotFoundError:
        # Replaced f-string with .format()
        print("INFO: Directory '{0}' does not exist, skipping.".format(path))
    except PermissionError:
        # Replaced f-string with .format()
        print("WARNING: Permission denied for directory '{0}'. Skipping contents.".format(path))
    except Exception as e:
        # Replaced f-string with .format()
        print("ERROR: Failed to list contents of '{0}': {1}".format(path, e))
    return contents


def get_installed_software_from_registry():
    """
    Retrieves installed software information from the Windows Registry.
    Returns a list of dictionaries, each representing an installed application.
    This function is Windows-specific.
    """
    installed_software = []
    uninstall_key_path = r"SOFTWARE\\Wow6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall"

    # Ensure winreg is available before attempting to use it
    if winreg is None:
        print("INFO: winreg module not available (not on Windows). Skipping registry scan.")
        return installed_software

    # --- MOVED REGISTRY LOGIC BACK INTO THIS FUNCTION ---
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
        # Replaced f-string with .format()
        print("WARNING: Registry path '{0}' not found. Skipping installed software info.".format(uninstall_key_path))
    except Exception as e:
        # Replaced f-string with .format()
        print("ERROR: Failed to retrieve installed software from registry: {0}".format(e))
    # --- END MOVED LOGIC ---
    return installed_software


# NEW Function to recursively convert Python data to YAML-like strings
def to_yaml_lines(data, indent_level=0):
    """
    Recursively converts a Python dictionary or list (from JSON)
    into a list of YAML-formatted strings.
    """
    lines = []
    indent = "  " * indent_level  # Use 2 spaces for indentation

    if isinstance(data, dict):
        for key, value in data.items():
            # Use json.dumps on the key for safety (e.g., if it has spaces)
            key_str = json.dumps(key)

            if isinstance(value, (dict, list)):
                lines.append(indent + key_str + ":")
                lines.extend(to_yaml_lines(value, indent_level + 1))
            else:
                # Simple value: key: value
                value_str = json.dumps(value)  # Use json.dumps to handle quotes, bools (true/false), nulls
                lines.append(indent + key_str + ": " + value_str)

    elif isinstance(data, list):
        for item in data:
            if isinstance(item, (dict, list)):
                # Complex item: Start with dash, then newline and indent for the item
                lines.append(indent + "-")  # The dash
                lines.extend(to_yaml_lines(item, indent_level + 1))  # The item's content, indented
            else:
                # Simple item: - value
                value_str = json.dumps(item)
                lines.append(indent + "- " + value_str)

    return lines


# NEW Function to read JSON and write YAML
def convert_json_to_yaml(json_file, yaml_file):
    """
    Reads a JSON file, converts its data to a basic YAML format,
    and writes it to a YAML file, without using the 'yaml' library.
    """
    print("INFO: Converting {0} to {1}...".format(json_file, yaml_file))
    try:
        # Read the JSON data
        # Use io.open for Python 2.7 compatibility
        with io.open(json_file, 'r', encoding='utf-8') as f:
            data = json.load(f)

        # Convert data to YAML string list
        yaml_lines = to_yaml_lines(data)

        # Write the YAML file
        # Use io.open for Python 2.7 compatibility
        with io.open(yaml_file, 'w', encoding='utf-8') as f:
            for line in yaml_lines:
                # In Python 2, json.dumps might return str, but if it has non-ASCII,
                # it's safer to ensure we are writing unicode.
                # However, json.dumps (default) escapes non-ASCII, so it returns str.
                # If we ensure_ascii=False, it returns unicode.
                # Let's assume to_yaml_lines returns unicode-compatible strings
                # or ASCII-safe str.
                if sys.version_info < (3, 0) and isinstance(line, str):
                    # If it's bytes (str in Py2), decode it for io.open
                    f.write(line.decode('utf-8') + u"\n")
                else:
                    # If it's unicode (str in Py3), write it directly
                    f.write(line + u"\n")


    except Exception as e:
        print("ERROR: Failed during JSON to YAML conversion: {0}".format(e))


def main():
    report_html_file = "report.html"
    summary_json_file = "summary.json"
    summary_yaml_file = "summary.yaml"  # Added YAML file name
    old_summary_json_file = "summary.json.old" # This is from the changelog logic, but not used here

    # Initialize collected_data as an OrderedDict to preserve order for JSON output
    # For Python 3.7+ regular dicts preserve insertion order, but OrderedDict is explicit
    collected_data = {}

    # --- Step 0: Manage old summary.json (This seems to be leftover from changelog logic) ---
    # if os.path.exists(summary_json_file):
    #     print("INFO: Previous summary.json found. Renaming to summary.json.old for comparison.")
    #     if os.path.exists(old_summary_json_file):
    #          os.remove(old_summary_json_file) # Ensure previous old file is removed
    #     os.rename(summary_json_file, old_summary_json_file)
    # --- This block seems unnecessary if changelog is removed, but harmless ---

    # Determine target directories based on OS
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

    # --- Collect data in the desired order for JSON and HTML ---

    # 1. Environment Variables
    print("INFO: Getting environment variables...")
    try:
        env_vars = dict(os.environ)
        collected_data["EnvironmentVariables"] = env_vars
        print("INFO: Successfully added contents of env variables to data.")
    except Exception as e:
        print("ERROR: Failed to get environment variables. Error: {0}".format(e))
        sys.exit(1)

    # 2. Directory Contents
    print("INFO: Getting directory contents...")
    for directory_path in target_directories:
        try:
            print("INFO: Processing directory: {0}".format(directory_path))
            if os.path.exists(directory_path):
                contents = get_directory_contents(directory_path)
                collected_data["Contents of {0}".format(directory_path)] = contents
                print("INFO: Successfully added contents of {0} to data.".format(directory_path))
            else:
                print("INFO: {0} does not exist, skipping.".format(directory_path))
        except Exception as e:
            print("ERROR: Failed to process directory {0}. Error: {1}".format(directory_path, e))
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

    print("INFO: Generating HTML report: {0}...".format(report_html_file))
    report.generate_html_report(collected_data, report_html_file)

    print("INFO: Writing collected data to {0}...".format(summary_json_file))
    try:
        # --- MODIFICATION: Conditional file opening for Py2/Py3 compatibility ---
        if sys.version_info >= (3, 0):
            # Python 3: Open in text mode with UTF-8 encoding
            with io.open(summary_json_file, 'w', encoding='utf-8') as json_f:
                json.dump(collected_data, json_f, indent=4, ensure_ascii=False)
        else:
            # Python 2: Open in binary write mode ('wb')
            # json.dump with ensure_ascii=False will write UTF-8 encoded bytes (str)
            with open(summary_json_file, 'wb') as json_f:
                json.dump(collected_data, json_f, indent=4, ensure_ascii=False)
        # --- END MODIFICATION ---

        print("INFO: Successfully wrote data to {0}.".format(summary_json_file))
    except Exception as e:
        print("ERROR: Failed to write data to {0}. Error: {1}".format(summary_json_file, e))
        sys.exit(1)

    # --- NEW Step: Convert JSON to YAML ---
    convert_json_to_yaml(summary_json_file, summary_yaml_file)


if __name__ == "__main__":
    main()
