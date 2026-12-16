import re


def extract_version(filename):
    """
    Extracts a version number from a given filename or package name based on common patterns.
    Prioritizes more specific patterns.
    """
    # Pattern 1: X.Y.Z or X-Y-Z or X_Y_Z (digits separated by . or - or _)
    # Covers: 3.3.9, 1.9.4, 2.21.0, 2.4.0, 8.4.0
    match = re.search(r'(\d+(?:[._-]\d+)+)', filename)
    if match:
        return match.group(1)

    # Pattern 2: vX.Y.Z (version prefixed with 'v')
    # Covers: v8.4.0
    match = re.search(r'[vV](\d+(?:[._-]\d+)+)', filename)
    if match:
        return match.group(1)

    # Pattern 3: X followed by 'u' and digits (e.g., 8u131)
    # Covers: 8u131
    match = re.search(r'(\d+u\d+)', filename)
    if match:
        return match.group(1)

    # Pattern 4: A broader pattern for versions in RPMs like 2.4.0-3.el7.x86_64.rpm
    # This needs to capture the actual version part carefully
    # It tries to find a version string that precedes common RPM/deb suffixes
    match = re.search(r'(\d+(?:\.\d+)*(?:-\d+)?)(?:\.el\d+)?(?:\.noarch|\.x86_64)?(?:\.deb)?\.rpm', filename)
    if match:
        return match.group(1)

    # Fallback: Simple digit sequence (e.g., if only '3' is the version)
    match = re.search(r'(\d+)', filename)
    if match:
        return match.group(1)

    return "N/A"


def get_tool_name(filename):
    """
    Extracts a cleaner tool name from the filename obtained from wget/curl/localinstall.
    This function is primarily for downloaded archives/rpms.
    """
    tool_name_lower = filename.lower()

    # Specific patterns for known tools to ensure correct naming
    if "apache-maven" in tool_name_lower:
        return "apache-maven"
    if "apache-ant" in tool_name_lower:
        return "apache-ant"
    if "node-v" in tool_name_lower:  # For node-v8.4.0-linux-x64.tar.gz
        return "node"
    if "jdk" in tool_name_lower:  # For jdk-8u131-linux-x64.rpm
        return "jdk"
    if "git-lfs" in tool_name_lower:
        return "git-lfs"
    if "git-" in tool_name_lower:  # For git-2.21.0.tar.gz
        return "git"
    if "gradle" in tool_name_lower:
        return "gradle"
    if "perl-http-message" in tool_name_lower:
        return "perl-HTTP-Message"
    if "perl-io-html" in tool_name_lower:
        return "perl-IO-HTML"
    if "perl-lwp-mediatypes" in tool_name_lower:
        return "perl-LWP-MediaTypes"
    if "perl-timedate" in tool_name_lower:
        return "perl-TimeDate"
    if "epel-release" in tool_name_lower:
        return "epel-release"
    if "newman" in tool_name_lower:  # Added from previous Dockerfile
        return "newman"

    # Fallback: remove common version patterns and extensions if specific patterns don't match
    temp_name = filename

    # Remove version string (if found) - doing this first can simplify later cleanup
    version = extract_version(filename)
    if version != "N/A":
        # Use regex replace to avoid issues with exact string matching (e.g., hyphens)
        temp_name = re.sub(r'(?:v|V)?' + re.escape(version), '', temp_name)

    # Remove common suffixes and extensions
    temp_name = re.sub(r'[-_]?(?:bin|linux-x64|all|el\d+|noarch|x86_64|[.]tar[.]gz|[.]zip|[.]rpm|[.]deb)$', '',
                       temp_name, flags=re.IGNORECASE)

    # Remove common prefixes/descriptive parts that are not part of the core name
    temp_name = re.sub(r'^(?:apache-|oracle-|node-|git-|gitlfs-|jdk-|perl-)', '', temp_name, flags=re.IGNORECASE)

    temp_name = temp_name.strip('.-_')

    return temp_name if temp_name else filename  # Return original if nothing extracted


def get_yum_tool_name(package_name):
    """
    Extracts a cleaner tool name for packages installed via yum.
    This often involves just the base package name, removing arch/release info.
    """
    tool_name_lower = package_name.lower()
    # Remove architecture, release, etc. from yum package names
    tool_name_lower = re.sub(r'\.noarch|\.x86_64|\.i686$', '', tool_name_lower)
    tool_name_lower = re.sub(r'-devel$|-devel\.\w+$|-c\+\+$', '', tool_name_lower)  # Remove -devel, -c++

    # Specific common yum package names that might be generic words but are tools
    if "openssh-server" in tool_name_lower: return "openssh-server"
    if "sudo" in tool_name_lower: return "sudo"
    if "bash" in tool_name_lower: return "bash"
    if "which" in tool_name_lower: return "which"
    if "cifs-utils" in tool_name_lower: return "cifs-utils"
    if "iputils" in tool_name_lower: return "iputils"
    if "wget" in tool_name_lower: return "wget"
    if "curl" in tool_name_lower: return "curl"
    if "zip" in tool_name_lower: return "zip"
    if "unzip" in tool_name_lower: return "unzip"
    if "tar" in tool_name_lower: return "tar"
    if "make" in tool_name_lower: return "make"
    if "gcc" in tool_name_lower and "gcc-c++" not in tool_name_lower: return "gcc"  # Distinguish gcc from gcc-c++
    if "xz" in tool_name_lower: return "xz"
    if "samba-client" in tool_name_lower: return "samba-client"
    if "git" in tool_name_lower and "git-lfs" not in tool_name_lower: return "git"  # Distinguish git from git-lfs
    if "cmake" in tool_name_lower: return "cmake"
    if "gcc-c++" in tool_name_lower: return "gcc-c++"
    if "python3-pip" in tool_name_lower: return "python3-pip"
    if "python3" in tool_name_lower: return "python3"
    if "zlib-devel" in tool_name_lower: return "zlib-devel"
    if "bzip2-devel" in tool_name_lower: return "bzip2-devel"
    if "libffi-devel" in tool_name_lower: return "libffi-devel"
    if "openssl11-devel" in tool_name_lower: return "openssl11-devel"
    if "yum-utils" in tool_name_lower: return "yum-utils"
    if "rsync" in tool_name_lower: return "rsync"
    if "p7zip" in tool_name_lower: return "p7zip"
    if "perl-libwww-perl" in tool_name_lower: return "perl-libwww-perl"
    if "yum-plugin-ovl" in tool_name_lower: return "yum-plugin-ovl"
    if "glibc-devel" in tool_name_lower: return "glibc-devel"
    if "libuuid-devel" in tool_name_lower: return "libuuid-devel"
    if "rpm-build" in tool_name_lower: return "rpm-build"
    if "perl-http-message" in tool_name_lower: return "perl-HTTP-Message"
    if "perl-io-html" in tool_name_lower: return "perl-IO-HTML"
    if "perl-lwp-mediatypes" in tool_name_lower: return "perl-LWP-MediaTypes"
    if "perl-timedate" in tool_name_lower: return "perl-TimeDate"

    return tool_name_lower.strip('.-_')


def get_apt_tool_name(package_name):
    """
    Extracts a cleaner tool name for packages installed via apt-get.
    """
    tool_name_lower = package_name.lower()

    # Specific patterns for apt packages
    if "openjdk-" in tool_name_lower and "jdk" in tool_name_lower:
        return "openjdk-jdk"  # e.g., openjdk-8-jdk
    if "python3-venv" in tool_name_lower:
        return "python3-venv"
    if "virtualenv" in tool_name_lower:
        return "virtualenv"
    if "p7zip-full" in tool_name_lower:
        return "p7zip-full"
    if "php-curl" in tool_name_lower:
        return "php-curl"
    if "golang-go" in tool_name_lower:
        return "golang-go"
    if "binutils" in tool_name_lower:
        return "binutils"
    if "g++" in tool_name_lower:
        return "g++"
    if "java-common" in tool_name_lower:
        return "java-common"
    if "npm" in tool_name_lower:
        return "npm"
    if "openssh-server" in tool_name_lower:
        return "openssh-server"
    if "xz-utils" in tool_name_lower:
        return "xz-utils"

    # General cleanup (less common for apt packages to have versions in name directly)
    tool_name_lower = re.sub(r'-\d+(\.\d+)?$', '', tool_name_lower)  # remove trailing -X or -X.Y versions

    return tool_name_lower.strip('.-_')


def analyze_dockerfile(dockerfile_content):
    """
    Analyzes Dockerfile content to identify tools installed via yum install, wget, or curl,
    and scripts made executable via chmod +x, extracting their versions where possible.
    """
    installed_tools = {
        "yum": [],
        "apt": [],  # New category for apt-get installs
        "wget": [],
        "curl": [],
        "chmod": []
    }

    lines = dockerfile_content.splitlines()

    # Regex patterns for specific commands
    yum_install_re = re.compile(
        r'(?:sudo\s+)?yum\s+(?:-y\s+)?(?:localinstall|install|update)\s+'
        r'(?:--nogpgcheck\s+--disablerepo=mlos\*\s+--enablerepo=centos\*\s+)?'  # Optional flags
        r'(.*?)(?:\s+--|\s*$)'  # Capture packages/URLs until end or --
    )
    apt_get_install_re = re.compile(
        r'(?:sudo\s+)?apt-get\s+(?:-y\s+)?install\s+'
        r'(.*?)(?:\s+--|\s*$)'  # Capture packages
    )
    wget_re = re.compile(
        r'wget(?:\s+--no-check-certificate)?(?:\s+--no-cookies)?(?:\s+--header\s+"Cookie:[^"]+")?\s+(?:".*?"\s+)?(?:-O\s+[^\s]+\s+)?([^\s"]+\.(?:tar\.gz|zip|rpm|deb))')
    curl_re = re.compile(r'curl\s+.*?--url\s+([^\s"]+\.(?:tar\.gz|zip|rpm|deb))')

    # Regex to identify script executions (e.g., /tmp/install-script.sh)
    # This is used to infer what scripts were made executable by chmod +x
    script_execution_re = re.compile(r'(?:^|\s)(?:[./]?tmp/|./)?([a-zA-Z0-9._-]+(?:\.sh|\.py|\.pl|\.rb|\.bash))(?:\s|$)')

    current_run_block_content = ""
    start_line_of_run_block = -1

    for i, line in enumerate(lines, 1):
        stripped_line = line.strip()

        # Accumulate multi-line RUN instructions
        if stripped_line.startswith('RUN'):
            if current_run_block_content:  # Process previous RUN block if it was multi-line
                process_run_block(current_run_block_content, start_line_of_run_block, installed_tools, yum_install_re,
                                  apt_get_install_re, wget_re, curl_re, script_execution_re)

            current_run_block_content = stripped_line[3:].strip()  # Start new block
            start_line_of_run_block = i

        elif current_run_block_content and stripped_line.endswith('\\'):
            current_run_block_content += " " + stripped_line[:-1].strip()  # Continue multi-line
        elif current_run_block_content:  # End of multi-line RUN or single-line RUN (no trailing '\')
            current_run_block_content += " " + stripped_line  # Append last part
            process_run_block(current_run_block_content, start_line_of_run_block, installed_tools, yum_install_re,
                              apt_get_install_re, wget_re, curl_re, script_execution_re)
            current_run_block_content = ""  # Reset
            start_line_of_run_block = -1
        # If line doesn't start with RUN and is not a continuation, it's ignored for RUN parsing

    # Process any remaining RUN block at the end of the file (important for files not ending with '\')
    if current_run_block_content:
        process_run_block(current_run_block_content, start_line_of_run_block, installed_tools, yum_install_re,
                          apt_get_install_re, wget_re, curl_re, script_execution_re)

    # Deduplicate within each category and sort
    deduplicated_tools = {key: [] for key in installed_tools}
    for method, tools_list in installed_tools.items():
        seen_tools = set()
        for tool_info in tools_list:
            # Use a combination of tool name and version for unique identification,
            # or just tool name if version is N/A (for yum/chmod)
            unique_key = (tool_info["tool"], tool_info["version"]) if tool_info["version"] != "N/A" else tool_info[
                "tool"]
            if unique_key not in seen_tools:
                deduplicated_tools[method].append(tool_info)
                seen_tools.add(unique_key)
        deduplicated_tools[method].sort(key=lambda x: x["tool"])

    return deduplicated_tools


def process_run_block(run_command_string, line_num, installed_tools, yum_install_re, apt_get_install_re, wget_re,
                      curl_re, script_execution_re):
    """
    Processes a single concatenated RUN command string.
    """
    # Split into individual commands using '&&'
    individual_commands = re.split(r'\s*&&\s*', run_command_string)

    for cmd in individual_commands:
        cmd = cmd.strip()
        if not cmd:  # Skip empty commands from double &&
            continue

        # Handle commands nested within 'su -c "..."'
        effective_cmd = cmd
        su_c_match = re.search(r'su\s+-[^\s]+\s+-c\s+(?:"|\')(.+?)(?:"|\')', cmd)
        if su_c_match:
            effective_cmd = su_c_match.group(1).strip()  # Use content inside quotes for parsing

        # --- Check for yum install/localinstall/update ---
        yum_match = yum_install_re.search(effective_cmd)
        if yum_match:
            packages_str = yum_match.group(1).strip()
            packages = re.split(r'\s+', packages_str)  # Split by spaces for packages/urls

            for pkg in packages:
                pkg = pkg.strip()
                if not pkg or pkg.startswith('-') or pkg.startswith('--') or pkg.startswith('&&') or pkg.startswith(
                        '#'):
                    continue

                    # Determine if it's a direct URL or a package name (for yum localinstall)
                if pkg.startswith('http://') or pkg.startswith('https://') or pkg.endswith('.rpm') or pkg.endswith(
                        '.deb') or pkg.endswith('.zip') or pkg.endswith('.tar.gz'):
                    filename = pkg.split('/')[-1]
                    tool_name = get_tool_name(filename)  # Use get_tool_name for downloaded files
                    version = extract_version(filename)
                    installed_tools["yum"].append({"tool": tool_name, "version": version, "source_line": line_num})
                else:
                    # Regular yum package name
                    tool_name = get_yum_tool_name(pkg)
                    version = extract_version(pkg)  # Attempt version from package name
                    installed_tools["yum"].append({"tool": tool_name, "version": version, "source_line": line_num})

        # --- Check for apt-get install ---
        apt_match = apt_get_install_re.search(effective_cmd)
        if apt_match:
            packages_str = apt_match.group(1).strip()
            packages = re.split(r'\s+', packages_str)  # Split by spaces

            for pkg in packages:
                pkg = pkg.strip()
                if not pkg or pkg.startswith('-') or pkg.startswith('--') or pkg.startswith('&&') or pkg.startswith(
                        '#'):
                    continue

                tool_name = get_apt_tool_name(pkg)
                version = extract_version(pkg)  # Try to extract version
                installed_tools["apt"].append({"tool": tool_name, "version": version, "source_line": line_num})

        # --- Check for wget ---
        wget_match = wget_re.search(effective_cmd)
        if wget_match:
            url = wget_match.group(1)
            filename = url.split('/')[-1]
            version = extract_version(filename)
            tool_name = get_tool_name(filename)  # Use get_tool_name for downloaded files
            installed_tools["wget"].append({"tool": tool_name, "version": version, "source_line": line_num})

        # --- Check for curl ---
        curl_match = curl_re.search(effective_cmd)
        if curl_match:
            url = curl_match.group(1)
            filename = url.split('/')[-1]
            version = extract_version(filename)
            tool_name = get_tool_name(filename)  # Use get_tool_name for downloaded files
            installed_tools["curl"].append({"tool": tool_name, "version": version, "source_line": line_num})

        # --- Identify directly executed scripts (which are likely chmod targets) ---
        # This will capture scripts like /tmp/install-openJDK.sh, install-python.sh
        for script_exec_match in script_execution_re.finditer(cmd):  # Use original cmd here
            script_name_raw = script_exec_match.group(1)
            script_name = script_name_raw
            # Clean up potential leading ./ or /tmp/ if present for display
            if script_name.startswith('./'):
                script_name = script_name[2:]
            if script_name.startswith('tmp/'):  # Catches /tmp/ or just tmp/
                script_name = script_name[4:]

            # Only add if it's not already in the chmod list (deduplication)
            already_captured = False
            for existing_tool in installed_tools["chmod"]:
                if existing_tool["tool"] == script_name:
                    already_captured = True
                    break

            if not already_captured:
                installed_tools["chmod"].append({"tool": script_name, "version": "N/A", "source_line": line_num})


def generate_html_output(installed_tools_data):
    """
    Generates an HTML string from the dictionary of installed tools with a modern UI.
    """
    html_output = """
    <!DOCTYPE html>
    <html lang="en">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Dockerfile Installed Tools Analysis</title>
        <link href="https://fonts.googleapis.com/css2?family=Roboto:wght@300;400;700&display=swap" rel="stylesheet">
        <style>
            body {
                font-family: 'Roboto', sans-serif;
                margin: 0;
                padding: 20px;
                background-color: #f4f7f6;
                color: #333;
            }
            .container {
                max-width: 960px;
                margin: 20px auto;
                background-color: #ffffff;
                padding: 30px;
                border-radius: 8px;
                box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
            }
            h1 {
                color: #2c3e50;
                text-align: center;
                margin-bottom: 30px;
                font-weight: 700;
            }
            h2 {
                color: #34495e;
                border-bottom: 2px solid #ecf0f1;
                padding-bottom: 10px;
                margin-top: 40px;
                font-weight: 400;
            }
            table {
                width: 100%;
                border-collapse: collapse;
                margin-top: 20px;
            }
            th, td {
                padding: 12px 15px;
                text-align: left;
                border-bottom: 1px solid #ddd;
            }
            th {
                background-color: #e9ecef;
                color: #34495e;
                font-weight: 700;
                text-transform: uppercase;
            }
            tr:hover {
                background-color: #f0f8ff;
            }
            tbody tr:nth-child(even) {
                background-color: #f8f8f8;
            }
            .no-data {
                text-align: center;
                color: #7f8c8d;
                padding: 20px;
            }
        </style>
    </head>
    <body>
        <div class="container">
            <h1>Dockerfile Analysis: Installed Tools</h1>
    """

    sections_found = False

    if installed_tools_data["yum"]:
        sections_found = True
        html_output += "<h2>Tools Installed via `yum install` or `yum localinstall`</h2>\n"
        html_output += "<table>\n<thead>\n<tr><th>Tool Name</th><th>Version</th><th>Source Line</th></tr>\n</thead>\n<tbody>\n"
        for tool_info in installed_tools_data["yum"]:
            html_output += f"<tr><td>{tool_info['tool']}</td><td>{tool_info['version']}</td><td>{tool_info['source_line']}</td></tr>\n"
        html_output += "</tbody>\n</table>\n"

    if installed_tools_data["apt"]:
        sections_found = True
        html_output += "<h2>Tools Installed via `apt-get install`</h2>\n"
        html_output += "<table>\n<thead>\n<tr><th>Tool Name</th><th>Version</th><th>Source Line</th></tr>\n</thead>\n<tbody>\n"
        for tool_info in installed_tools_data["apt"]:
            html_output += f"<tr><td>{tool_info['tool']}</td><td>{tool_info['version']}</td><td>{tool_info['source_line']}</td></tr>\n"
        html_output += "</tbody>\n</table>\n"

    if installed_tools_data["wget"]:
        sections_found = True
        html_output += "<h2>Tools Downloaded/Installed via `wget`</h2>\n"
        html_output += "<table>\n<thead>\n<tr><th>Tool Name</th><th>Version</th><th>Source Line</th></tr>\n</thead>\n<tbody>\n"
        for tool_info in installed_tools_data["wget"]:
            html_output += f"<tr><td>{tool_info['tool']}</td><td>{tool_info['version']}</td><td>{tool_info['source_line']}</td></tr>\n"
        html_output += "</tbody>\n</table>\n"

    if installed_tools_data["curl"]:
        sections_found = True
        html_output += "<h2>Tools Downloaded/Installed via `curl`</h2>\n"
        html_output += "<table>\n<thead>\n<tr><th>Tool Name</th><th>Version</th><th>Source Line</th></tr>\n</thead>\n<tbody>\n"
        for tool_info in installed_tools_data["curl"]:
            html_output += f"<tr><td>{tool_info['tool']}</td><td>{tool_info['version']}</td><td>{tool_info['source_line']}</td></tr>\n"
        html_output += "</tbody>\n</table>\n"

    if installed_tools_data["chmod"]:
        sections_found = True
        html_output += "<h2>Scripts made executable and/or executed</h2>\n"
        html_output += "<table>\n<thead>\n<tr><th>Script Name</th><th>Source Line</th></tr>\n</thead>\n<tbody>\n"
        for script_info in installed_tools_data["chmod"]:
            html_output += f"<tr><td>{script_info['tool']}</td><td>{script_info['source_line']}</td></tr>\n"
        html_output += "</tbody>\n</table>\n"

    if not sections_found:
        html_output += "<p class=\"no-data\">No identifiable tool installations or executable scripts found.</p>\n"

    html_output += """
        </div>
    </body>
    </html>
    """
    return html_output


# Your Dockerfile content
dockerfile_content = """
# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

FROM artifactory.trellix.com/orbit-dockerhub-remote/ubuntu:22.04

INCLUDE+ config/Dockerfile
INCLUDE+ config/ubuntu/Dockerfile.before

RUN apt-get install -y \
    binutils \
    g++ \
    golang-go \
    java-common \
    npm \
    openjdk-8-jdk \
    openssh-server \
    p7zip-full \
    php-curl \
    python3-venv \
    virtualenv \
    xz-utils

INCLUDE+ config/ubuntu/Dockerfile.ssh
INCLUDE+ config/ubuntu/Dockerfile.after

RUN /tmp/install-python.sh
"""

if __name__ == "__main__":
    installed_data = analyze_dockerfile(dockerfile_content)
    html_output = generate_html_output(installed_data)

    # Save the HTML output to a file
    with open("dockerfile_analysis.html", "w") as f:
        f.write(html_output)

    print("Analysis complete. The results have been saved to 'dockerfile_analysis.html'")