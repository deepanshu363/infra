# config.py
import os

TARGET_DIRECTORIES_CONFIG = {
    'win': [
        r"E:\tools",
        r"C:\Tools\OpenJDK",
        r"C:\Tools",
        r"C:\Program Files",
        r"C:\Program Files (x86)"
    ],
    'linux': [
        #"/usr/bin",
        "/usr/local/bin",
        "/opt/apps",
        "/etc",  # Common configuration directory
        os.path.expanduser("~/.local/bin") # Example for user-specific tools
    ],
    'darwin': [  # macOS (OSX)
        "/Applications",
        # "/Library",
        # "/System/Library",
        "/usr/bin",  # Common for Homebrew installations
        "/etc",
        os.path.expanduser("~/Applications") # Example for user-specific applications
    ]
}
