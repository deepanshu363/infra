import sys
import json


def generate_html_report(data, output_file="report.html"):
    """
    Generates a self-contained HTML report with the collected system information.
    The data is embedded directly into the HTML as a JavaScript variable.
    """
    # Convert Python dictionary to a JSON string (raw JSON)
    data_json_string_raw = json.dumps(data, indent=4)

    # HTML content with embedded JavaScript data
    # All literal curly braces in CSS and JS are doubled ({{, }}) for .format() compatibility.
    # The raw JSON string is directly embedded as a JS object literal.
    html_content = """
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>System Information Report</title>
    <script src="https://cdn.tailwindcss.com"></script>
    <style>
        body {{
            font-family: 'Inter', sans-serif;
            background-color: rgb(243, 244, 246);
            color: rgb(55, 65, 81);
        }}
        .container {{
            max-width: 1200px;
        }}
        .section-header {{
            cursor: pointer;
            user-select: none;
            display: flex;
            justify-content: space-between;
            align-items: center;
        }}
        .section-content {{
            max-height: 0;
            overflow: hidden;
            transition: max-height 0.3s ease-out;
        }}
        /* INCREASED max-height significantly */
        .section-content.expanded {{
            max-height: 99999px; /* A very large value to accommodate extensive content */
            transition: max-height 0.8s ease-in; /* Slightly longer transition for very large content */
        }}
        .arrow {{
            transition: transform 0.3s ease;
        }}
        .expanded .arrow {{
            transform: rotate(90deg);
        }}
        table {{
            width: 100%;
            border-collapse: collapse;
            margin-top: 1rem;
        }}
        th, td {{
            padding: 0.75rem;
            text-align: left;
            border-bottom: 1px solid rgb(229, 231, 235);
        }}
        th {{
            background-color: rgb(224, 231, 255);
            font-weight: 600;
            color: rgb(59, 130, 246);
        }}
        tr:hover {{
            background-color: rgb(239, 246, 255);
        }}
        #searchInput {{
            padding: 0.75rem 1rem;
            border: 1px solid rgb(209, 213, 219);
            border-radius: 0.5rem;
            width: 100%;
            box-shadow: inset 0 1px 2px rgba(0,0,0,0.05);
            transition: border-color 0.2s ease-in-out, box-shadow 0.2s ease-in-out;
        }}
        #searchInput:focus {{
            outline: none;
            border-color: rgb(96, 165, 250);
            box-shadow: 0 0 0 3px rgba(96, 165, 250, 0.4);
        }}
    </style>

    <script>
        // Function to toggle section visibility (moved to head for early definition)
        function toggleSection(id) {{
            const element = document.getElementById(id);
            element.classList.toggle('expanded');
        }}

        // Function to HTML escape strings for safe rendering
        function escapeHtml(unsafe) {{
            return unsafe
                .replace(/&/g, "&amp;")
                .replace(/</g, "&lt;")
                .replace(/>/g, "&gt;")
                .replace(/"/g, "&quot;")
                .replace(/'/g, "&#039;");
        }}
    </script>
</head>
<body class="p-4 sm:p-6 md:p-8">
    <div class="container mx-auto bg-white p-6 sm:p-8 rounded-xl shadow-lg">
        <header class="text-center mb-8">
            <h1 class="text-4xl font-extrabold text-indigo-700 mb-2">System Information Report</h1>
            <p class="text-lg text-gray-600">Detailed overview of system directories and environment variables.</p>
        </header>

        <div class="mb-6 p-4 bg-blue-50 rounded-lg shadow-inner">
            <label for="searchInput" class="block text-lg font-medium text-blue-800 mb-2">Search Directory Contents:</label>
            <input type="text" id="searchInput" placeholder="Type to filter by name or path..." class="text-gray-700">
        </div>

        <section id="env-vars-section" class="mb-8 bg-gray-50 p-6 rounded-xl shadow-md">
            <div class="section-header flex items-center justify-between p-4 bg-indigo-100 rounded-lg shadow-sm hover:bg-indigo-200 transition duration-200" onclick="toggleSection('env-vars-list')">
                <h2 class="text-2xl font-bold text-indigo-800">Environment Variables</h2>
                <svg class="arrow w-6 h-6 text-indigo-800" fill="none" stroke="currentColor" viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7"></path></svg>
            </div>
            <div id="env-vars-list" class="section-content mt-4">
                <p class="text-gray-500 text-center py-4" id="loading-env">Loading environment variables...</p>
                </div>
        </section>

        <section id="directory-contents-section" class="mb-8 bg-gray-50 p-6 rounded-xl shadow-md">
            <div class="section-header flex items-center justify-between p-4 bg-indigo-100 rounded-lg shadow-sm hover:bg-indigo-200 transition duration-200" onclick="toggleSection('directory-contents-list')">
                <h2 class="text-2xl font-bold text-indigo-800">Directory Contents</h2>
                <svg class="arrow w-6 h-6 text-indigo-800" fill="none" stroke="currentColor" viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7"></path></svg>
            </div>
            <div id="directory-contents-list" class="section-content mt-4">
                <p class="text-gray-500 text-center py-4" id="loading-directories">Loading directory data...</p>
                </div>
        </section>

        <section id="installed-software-section" class="mb-8 bg-gray-50 p-6 rounded-xl shadow-md">
            <div class="section-header flex items-center justify-between p-4 bg-indigo-100 rounded-lg shadow-sm hover:bg-indigo-200 transition duration-200" onclick="toggleSection('installed-software-list')">
                <h2 class="text-2xl font-bold text-indigo-800">Installed Software (Windows Registry)</h2>
                <svg class="arrow w-6 h-6 text-indigo-800" fill="none" stroke="currentColor" viewBox="0 0 24 24" xmlns="http://www.w3.org/2000/svg"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7"></path></svg>
            </div>
            <div id="installed-software-list" class="section-content mt-4">
                <p class="text-gray-500 text-center py-4" id="loading-installed-software">Loading installed software data...</p>
                </div>
        </section>
    </div>

    <script>
        // Embed the data directly from Python
        const systemInfoData = {js_data_placeholder};

        let allDirectoryData = systemInfoData; // Data is now directly available

        // Function to render directory contents
        function renderDirectoryContents(data, filterText = '') {{
            const container = document.getElementById('directory-contents-list');
            container.innerHTML = ''; // Clear previous content

            let hasContent = false;
            for (const key in data) {{
                // Only process keys that represent directory contents
                if (key.startsWith('Contents of ')) {{
                    const directoryPath = key.replace('Contents of ', '');
                    const items = data[key];

                    // Ensure items is an array before filtering
                    if (!Array.isArray(items)) {{
                        console.warn('Expected array for directory contents, but got:', items);
                        continue; // Skip if not an array
                    }}

                    // Filter items if filterText is provided
                    const filteredItems = items.filter(item =>
                        // Ensure item.Name and item.Path exist before calling toLowerCase
                        (item.Name && item.Name.toLowerCase().includes(filterText.toLowerCase())) ||
                        (item.Path && item.Path.toLowerCase().includes(filterText.toLowerCase()))
                    );

                    if (filteredItems.length > 0) {{
                        hasContent = true;
                        const dirDiv = document.createElement('div');
                        dirDiv.className = 'mb-6 p-4 bg-white rounded-lg shadow-inner';
                        // Using standard string concatenation for innerHTML
                        dirDiv.innerHTML =
                            '<h3 class="text-xl font-semibold text-gray-700 mb-3">' + escapeHtml(directoryPath) + '</h3>' +
                            '<div class="overflow-x-auto">' +
                                '<table class="min-w-full">' +
                                    '<thead>' +
                                        '<tr>' +
                                            '<th class="w-1/3">Name</th>' +
                                            '<th class="w-1/2">Path</th>' +
                                            '<th class="w-1/6">Last Write Time</th>' +
                                        '</tr>' +
                                    '</thead>' +
                                    '<tbody>' +
                                        filteredItems.map(item =>
                                            '<tr>' +
                                                '<td>' + escapeHtml(item.Name || 'N/A') + '</td>' +
                                                '<td>' + escapeHtml(item.Path || 'N/A') + '</td>' +
                                                '<td>' + (item.LastWriteTime ? new Date(item.LastWriteTime).toLocaleString() : 'N/A') + '</td>' +
                                            '</tr>'
                                        ).join('') +
                                    '</tbody>' +
                                '</table>' +
                            '</div>';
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
                // Using standard string concatenation for innerHTML
                envDiv.innerHTML =
                    '<div class="overflow-x-auto">' +
                        '<table class="min-w-full">' +
                            '<thead>' +
                                '<tr>' +
                                    '<th class="w-1/3">Variable Name</th>' +
                                    '<th class="w-2/3">Value</th>' +
                                '</tr>' +
                            '</thead>' +
                            '<tbody>' +
                                Object.entries(envVars).map(([key, value]) =>
                                    '<tr>' +
                                        '<td class="font-mono text-sm break-all">' + escapeHtml(key || 'N/A') + '</td>' +
                                        '<td class="font-mono text-sm break-all">' + escapeHtml(value || 'N/A') + '</td>' +
                                    '</tr>'
                                ).join('') +
                            '</tbody>' +
                        '</table>' +
                    '</div>';
                container.appendChild(envDiv);
            }} else {{
                container.innerHTML = '<p class="text-gray-500 text-center py-4">No environment variables found.</p>';
            }}
        }}

        // Function to render installed software
        function renderInstalledSoftware(data) {{
            const container = document.getElementById('installed-software-list');
            container.innerHTML = ''; // Clear previous content

            const installedSoftware = data['Installed Software (Registry)'];
            // Ensure installedSoftware is an array before checking length
            if (Array.isArray(installedSoftware) && installedSoftware.length > 0) {{
                const softwareDiv = document.createElement('div');
                softwareDiv.className = 'p-4 bg-white rounded-lg shadow-inner';
                softwareDiv.innerHTML =
                    '<div class="overflow-x-auto">' +
                        '<table class="min-w-full">' +
                            '<thead>' +
                                '<tr>' +
                                    '<th class="w-1/3">Display Name</th>' +
                                    '<th class="w-1/6">Version</th>' +
                                    '<th class="w-1/2">Install Location</th>' +
                                '</tr>' +
                            '</thead>' +
                            '<tbody>' +
                                installedSoftware.map(item =>
                                    '<tr>' +
                                        '<td>' + escapeHtml(item.DisplayName || 'N/A') + '</td>' +
                                        '<td>' + escapeHtml(item.DisplayVersion || 'N/A') + '</td>' +
                                        '<td>' + escapeHtml(item.InstallLocation || 'N/A') + '</td>' +
                                    '</tr>'
                                ).join('') +
                            '</tbody>' +
                        '</table>' +
                    '</div>';
                container.appendChild(softwareDiv);
            }} else {{
                container.innerHTML = '<p class="text-gray-500 text-center py-4">No installed software information found (or not a Windows system).</p>';
            }}
        }}

        // Initial rendering when the DOM is loaded
        document.addEventListener('DOMContentLoaded', () => {{
            // Render in the desired order: 1. Env variables, 2. Directory contents, 3. Installed software
            renderEnvironmentVariables(systemInfoData);
            renderDirectoryContents(systemInfoData);
            renderInstalledSoftware(systemInfoData);

            // Remove loading messages after data is loaded
            const loadingDir = document.getElementById('loading-directories');
            if (loadingDir) loadingDir.remove();
            const loadingEnv = document.getElementById('loading-env');
            if (loadingEnv) loadingEnv.remove();
            const loadingSoftware = document.getElementById('loading-installed-software');
            if (loadingSoftware) loadingSoftware.remove();
        }});

        // Event listener for search input
        const searchInput = document.getElementById('searchInput');
        searchInput.addEventListener('input', (event) => {{
            // Re-render all sections that can be filtered if needed, or just directory contents
            renderDirectoryContents(allDirectoryData, event.target.value);
            // If you want to filter installed software too, you'd need a separate filter for it
        }});
    </script>
</body>
</html>
""".format(js_data_placeholder=data_json_string_raw)
    try:
        with open(output_file, 'w') as f:
            f.write(html_content)
        print("INFO: Successfully generated HTML report at {0}".format(output_file))
    except Exception as e:
        print("ERROR: Failed to generate HTML report: {0}".format(e))
        sys.exit(1)


# import sys
# import json
# # No need for yaml here, as the script generates the HTML report
# # by embedding the Python dictionary (data) which is serialized to JSON.
#
#
# def generate_html_report(data, output_file="report.html"):
#     """
#     Generates a self-contained HTML report with the collected system information.
#     The data is embedded directly into the HTML as a JavaScript variable.
#     """
#     # 1. Convert Python dictionary (data) to a raw JSON string for embedding
#     # We use json.dumps here to serialize the data, even though the source is YAML,
#     # because web browsers rely on JSON for data interchange.
#     data_json_string_raw = json.dumps(data)
#
#     # 2. Escape the JSON string to be safely inserted into a JavaScript string literal
#     # This handles backslashes, single quotes, and the literal </script> tag
#     js_escaped_json_string = data_json_string_raw.replace('\\', '\\\\').replace("'", "\\'").replace('</script>', '<\\/script>')
#
#     # Read the HTML template file
#     try:
#         # Note: In a real system, the HTML template should be pure and free of
#         # unescaped Python format characters ({, }).
#         with open('report_template.html', 'r', encoding='utf-8') as f:
#             html_template_content = f.read()
#     except FileNotFoundError:
#         print("ERROR: 'report_template.html' not found. Please ensure it's in the same directory.")
#         sys.exit(1)
#     except Exception as e:
#         print("ERROR: Failed to read 'report_template.html': {0}".format(e))
#         sys.exit(1)
#
#     # 3. Format the template by injecting the safely escaped JSON string
#     # The HTML template uses JSON.parse('{system_info_data_json}')
#     html_content = html_template_content.format(system_info_data_json=js_escaped_json_string)
#
#     try:
#         with open(output_file, 'w', encoding='utf-8') as f:
#             f.write(html_content)
#         print("INFO: Successfully generated HTML report at {0}".format(output_file))
#     except Exception as e:
#         print("ERROR: Failed to generate HTML report: {0}".format(e))
#         sys.exit(1)

