#!/bin/bash

# ==============================================================================
# Init.d Service Check and Restore Script
#
# This script checks for the existence of a specified service script in the
# standard /etc/init.d/ directory. If the script is missing, it attempts to
# restore a backup copy from the designated backup directory.
#
# ==============================================================================

# 1. Name of the service script
SERVICE_NAME="NRA"

# 2. Directory where the service script should reside
INITD_DIR="/etc/init.d"

# 3. Location of the backup copy of the service script
BACKUP_DIR="/var/home/root/NRA/Backup"

# 4. Log file path
LOG_FILE="/var/log/NRA_CheckService.log"


# --- Helper Logic ---

# Function to log messages with timestamp
log_message() {
   echo "$(date '+%Y-%m-%d %H:%M:%S') - $1" >> "$LOG_FILE"
}

# Create log file if it doesn't exist
if [ ! -f "$LOG_FILE" ]; then
   touch "$LOG_FILE"
   chmod 644 "$LOG_FILE"
   log_message "Log file created."
fi


# --- Script Logic ---

INITD_PATH="${INITD_DIR}/${SERVICE_NAME}"
BACKUP_PATH="${BACKUP_DIR}/${SERVICE_NAME}"

# echo "--- Service Restoration Check ---"
# echo "Target Service Name: ${SERVICE_NAME}"

# 1. Check if the service script already exists in the init.d directory
if [ -f "$INITD_PATH" ]; then
    log_message "[$SERVICE_NAME] FOUND at ${INITD_PATH}."
    log_message "Status: SUCCESS. No action required."
    exit 0
else
    log_message "[$SERVICE_NAME] MISSING from ${INITD_PATH}."

    # 2. Attempt to restore the backup
    log_message "Attempting to restore from backup directory: ${BACKUP_DIR}"

    if [ -f "$BACKUP_PATH" ]; then
        log_message "Backup file FOUND at ${BACKUP_PATH}."

        # for cp cmd to work need to mount since this a Read-Only file system
        mount -o remount,rw /

        # Copy the file, preserving permissions if possible (-p)
        if cp -p "$BACKUP_PATH" "$INITD_PATH"; then
            log_message "Copy successful. Restored script to ${INITD_PATH}."

            # Ensure the script is executable
            chmod +x "$INITD_PATH"
            log_message "Permissions updated: script is now executable (+x)."

            # Adding new NRA service to be managed by chkconfig
            /sbin/chkconfig --add NRA

            # Start the NRA Service
            /sbin/service NRA start

            exit 0
        else
            log_message "Status: ERROR. Failed to copy the backup file. Check user permissions or directory existence."
            exit 1
        fi
    else
        log_message "Status: ERROR. Backup file NOT FOUND at ${BACKUP_PATH}. Cannot restore."
        exit 2
    fi
fi
