import os
import sys
import json
import datetime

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
                print("WARNING: Could not get info for '{0}': {1}".format(item_path, e))
    except FileNotFoundError:
        print("INFO: Directory '{0}' does not exist, skipping.".format(path))
    except PermissionError:
        print("WARNING: Permission denied for directory '{0}'. Skipping contents.".format(path))
    except Exception as e:
        print("ERROR: Failed to list contents of '{0}': {1}".format(path, e))
    return contents

def generate_html_report(data, output_file="report.html"):
    """
    Generates a self-contained HTML report with the collected system information.
    The data is embedded directly into the HTML as a JavaScript variable.
    """
    # Convert Python dictionary to a JSON string for embedding in JavaScript
    data_json_string = json.dumps(data, indent=4)

    # Use a regular multi-line string and .format() for embedding data_json_string
    # All curly braces in CSS and JavaScript literals are now escaped by doubling them.
    html_content = """
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>System Information Report</title>
    <!-- Tailwind CSS CDN -->
    <script src="https://cdn.tailwindcss.com"></script>
    <style>
        /* Custom styles for Inter font and general body */
        body {{
            font-family: 'Inter', sans-serif;
            background-color: #f3f4f6; /* Light gray background */
            color: #374151; /* Dark gray text */
        }}
        .container {{
            max-width: 1200px;
        }}
        .section-header {{
            cursor: pointer;
            user-select: none; /* Prevent text selection on click */
            display: flex;
            justify-content: space-between;
            align-items: center;
        }}
        .section-content {{
            max-height: 0;
            overflow: hidden;
            transition: max-height 0.3s ease-out;
            /* Added for scrolling within the section */
            overflow-y: auto; /* Enables vertical scrolling when content overflows */
        }}
        .section-content.expanded {{
            max-height: none; /* Allow content to expand fully */
            transition: max-height 0.5s ease-in;
        }}
        .arrow {{
            transition: transform 0.3s ease;
        }}
        .expanded .arrow {{
            transform: rotate(90deg);
        }}
        /* Style for tables */
        table {{
            width: 100%;
            border-collapse: collapse;
            margin-top: 1rem;
        }}
        th, td {{
            padding: 0.75rem;
            text-align: left;
            border-bottom: 1px solid #e5e7eb; /* Light gray border */
        }}
        th {{
            background-color: #e0e7ff; /* Light blue header */
            font-weight: 600;
            color: #3b82f6; /* Blue text */
        }}
        tr:hover {{
            background-color: #eff6ff; /* Lighter blue on hover */
        }}
        /* Styling for search input */
        #searchInput {{
            padding: 0.75rem 1rem;
            border: 1px solid #d1d5db;
            border-radius: 0.5rem;
            width: 100%;
            box-shadow: inset 0 1px 2px rgba(0,0,0,0.05);
            transition: border-color 0.2s ease-in-out, box-shadow 0.2s ease-in-out;
        }}
        #searchInput:focus {{
            outline: none;
            border-color: #60a5fa;
            box-shadow: 0 0 0 3px rgba(96, 165, 250, 0.4);
        }}
    </style>
</head>
<body class="p-4 sm:p-6 md:p-8">
    <div class="container mx-auto bg-white p-6 sm:p-8 rounded-xl shadow-lg">
        <header class="text-center mb-8">
            <h1 class="text-4xl font-extrabold text-indigo-700 mb-2">System Information Report</h1>
            <p class="text-lg text-gray-600">Detailed overview of system directories and environment variables.</p>
        </header>

        <!-- Search Bar for Directory Contents -->
        <div class="mb-6 p-4 bg-blue-50 rounded-lg shadow-inner">
            <label for="searchInput" class="block text-lg font-medium text-blue-800 mb-2">Search Directory Contents:</label>
            <input type="text" id="searchInput" placeholder="Type to filter by name or path..." class="text-gray-700">
        </div>

        <!-- Directory Contents Section -->
        <section id="directory-contents-section" class="mb-8 bg-gray-50 p-6 rounded-xl shadow-md">
            <div class="section-header flex items-center justify-between p-4 bg-indigo-100 rounded-lg shadow-sm hover:bg-indigo-200 transition duration-200" onclick="toggleSection('directory-contents-list')">
                <h2 class="text-2xl font-bold text-indigo-800">Directory Contents</h2>
                <svg class="arrow w-6 h-6 text-indigo-800" fill="none" stroke="currentColor" viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7"></path></svg>
            </div>
            <div id="directory-contents-list" class="section-content mt-4">
                <p class="text-gray-500 text-center py-4" id="loading-directories">Loading directory data...</p>
                <!-- Directory content will be loaded here by JavaScript -->
            </div>
        </section>

        <!-- Environment Variables Section -->
        <section id="env-vars-section" class="bg-gray-50 p-6 rounded-xl shadow-md">
            <div class="section-header flex items-center justify-between p-4 bg-indigo-100 rounded-lg shadow-sm hover:bg-indigo-200 transition duration-200" onclick="toggleSection('env-vars-list')">
                <h2 class="text-2xl font-bold text-indigo-800">Environment Variables</h2>
                <svg class="arrow w-6 h-6 text-indigo-800" fill="none" stroke="currentColor" viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7"></path></svg>
            </div>
            <div id="env-vars-list" class="section-content mt-4">
                <p class="text-gray-500 text-center py-4" id="loading-env">Loading environment variables...</p>
                <!-- Environment variables will be loaded here by JavaScript -->
            </div>
        </section>
    </div>

    <script>
        // Embed the data directly from Python
        const systemInfoData = {js_data_placeholder};

        // Function to toggle section visibility
        function toggleSection(id) {{
            const element = document.getElementById(id);
            element.classList.toggle('expanded');
        }}

        let allDirectoryData = systemInfoData; // Data is now directly available

        // Function to render directory contents
        function renderDirectoryContents(data, filterText = '') {{
            const container = document.getElementById('directory-contents-list');
            container.innerHTML = ''; // Clear previous content

            let hasContent = false;
            for (const key in data) {{
                if (key.startsWith('Contents of ')) {{
                    const directoryPath = key.replace('Contents of ', '');
                    const items = data[key];

                    // Filter items if filterText is provided
                    const filteredItems = items.filter(item =>
                        item.Name.toLowerCase().includes(filterText.toLowerCase()) ||
                        item.Path.toLowerCase().includes(filterText.toLowerCase())
                    );

                    if (filteredItems.length > 0) {{
                        hasContent = true;
                        const dirDiv = document.createElement('div');
                        dirDiv.className = 'mb-6 p-4 bg-white rounded-lg shadow-inner';
                        dirDiv.innerHTML = `
                            <h3 class="text-xl font-semibold text-gray-700 mb-3">${{directoryPath}}</h3>
                            <div class="overflow-x-auto">
                                <table class="min-w-full">
                                    <thead>
                                        <tr>
                                            <th class="w-1/3">Name</th>
                                            <th class="w-1/2">Path</th>
                                            <th class="w-1/6">Last Write Time</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        ${{filteredItems.map(item => `
                                            <tr>
                                                <td>${{item.Name}}</td>
                                                <td>${{item.Path}}</td>
                                                <td>${{new Date(item.LastWriteTime).toLocaleString()}}</td>
                                            </tr>
                                        `).join('')}}
                                    </tbody>
                                </table>
                            </div>
                        `;
                        container.appendChild(dirDiv);
                    }}
                }}
            }}

            if (!hasContent && filterText) {{
                container.innerHTML = '<p class="text-gray-500 text-center py-4">No matching items found.</p>';
            }} else if (!hasContent) {{
                container.innerHTML = '<p class="text-gray-500 text-center py-4">No directory contents available or directories do not exist.</p>';
            }}
        }}

        // Function to render environment variables
        function renderEnvironmentVariables(data) {{
            const container = document.getElementById('env-vars-list');
            container.innerHTML = ''; // Clear previous content

            const envVars = data.EnvironmentVariables;
            if (envVars && Object.keys(envVars).length > 0) {{
                const envDiv = document.createElement('div');
                envDiv.className = 'p-4 bg-white rounded-lg shadow-inner';
                envDiv.innerHTML = `
                    <div class="overflow-x-auto">
                        <table class="min-w-full">
                            <thead>
                                <tr>
                                    <th class="w-1/3">Variable Name</th>
                                    <th class="w-2/3">Value</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${{Object.entries(envVars).map(([key, value]) => `
                                    <tr>
                                        <td class="font-mono text-sm break-all">${{key}}</td>
                                        <td class="font-mono text-sm break-all">${{value}}</td>
                                    </tr>
                                `).join('')}}
                            </tbody>
                        </table>
                    </div>
                `;
                container.appendChild(envDiv);
            }} else {{
                container.innerHTML = '<p class="text-gray-500 text-center py-4">No environment variables found.</p>';
            }}
        }}

        // Initial rendering when the DOM is loaded
        document.addEventListener('DOMContentLoaded', () => {{
            renderDirectoryContents(systemInfoData);
            renderEnvironmentVariables(systemInfoData);

            // Remove loading messages after data is loaded
            const loadingDir = document.getElementById('loading-directories');
            if (loadingDir) loadingDir.remove();
            const loadingEnv = document.getElementById('loading-env');
            if (loadingEnv) loadingEnv.remove();
        }});

        // Event listener for search input
        const searchInput = document.getElementById('searchInput');
        searchInput.addEventListener('input', (event) => {{
            renderDirectoryContents(allDirectoryData, event.target.value);
        }});
    </script>
</body>
</html>
""".format(js_data_placeholder=data_json_string)
    try:
        # Removed 'encoding' argument for broader compatibility with older Python versions
        with open(output_file, 'w') as f:
            f.write(html_content)
        print("INFO: Successfully generated HTML report at {0}".format(output_file))
    except Exception as e:
        print("ERROR: Failed to generate HTML report: {0}".format(e))
        sys.exit(1)


def main():
    report_html_file = "report.html"
    summary_json_file = "summary.json"  # Define the JSON output file
    collected_data = {}

    # Define the directories to scan based on the operating system
    # This makes the script more versatile for Windows, Linux, and VM environments.
    if sys.platform.startswith('win'):
        target_directories = [
            r"E:\tools",
            r"C:\Tools\OpenJDK",
            r"C:\Tools",
            r"C:\Program Files",
            r"C:\Program Files (x86)"
        ]
    elif sys.platform.startswith('linux'):
        target_directories = [
            "/usr/bin",
            #"/usr/local/bin",
            "/opt/apps",
            "/etc"  # Common configuration directory
        ]
    elif sys.platform.startswith('darwin'):  # macOS (OSX)
        target_directories = [
            "/Applications",
            #"/Library",
            #"/System/Library",
            "/usr/local/bin",  # Common for Homebrew installations
            "/etc"
        ]
    else:
        print("INFO: Unsupported operating system detected. Defaulting to common paths.")
        target_directories = []  # Or define a generic set if desired

    # --- Part 1: Get contents of specified directories ---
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

    # --- Part 2: Add the env variables ---
    try:
        print("INFO: Getting environment variables...")
        env_vars = dict(os.environ)  # Convert os.environ to a regular dictionary
        collected_data["EnvironmentVariables"] = env_vars
        print("INFO: Successfully added contents of env variables to data.")
    except Exception as e:
        print("ERROR: Failed to get environment variables. Error: {0}".format(e))
        sys.exit(1)

    # --- Part 3: Generate the HTML report ---
    print("INFO: Generating HTML report: {0}...".format(report_html_file))
    # print(collected_data) # This can print a lot of data, uncomment if needed for debugging
    generate_html_report(collected_data, report_html_file)

    # --- Part 4: Generate the JSON summary file ---
    print("INFO: Writing collected data to {0}...".format(summary_json_file))
    try:
        # print(collected_data) # This can print a lot of data, uncomment if needed for debugging
        # Removed 'encoding' argument for broader compatibility with older Python versions
        with open(summary_json_file, 'w') as json_f:
            json.dump(collected_data, json_f, indent=4)  # Use indent for pretty printing
        print("INFO: Successfully wrote data to {0}.".format(summary_json_file))
    except Exception as e:
        print("ERROR: Failed to write data to {0}. Error: {1}".format(summary_json_file, e))
        sys.exit(1)


if __name__ == "__main__":
    main()
