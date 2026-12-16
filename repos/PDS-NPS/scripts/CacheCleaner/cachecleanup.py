# !/usr/bin/env python3
"""
Cache Server Cleanup Tool - Consolidated Version

Intelligent cleanup of cache servers via SSH with access.txt protection.
https://confluence.trellix.com/spaces/PDSI/pages/29040928/DevOps+Scripts#DevOpsScripts-CacheServerCleanupTool
"""

import argparse
import logging
import sys
import os
import posixpath
import stat
import paramiko
from datetime import datetime
from typing import Dict, List, Set, Optional
from dataclasses import dataclass
from cda_cache_server_rw_cred import CdaCacheServerRWCred
from pkg_resources import require
exclude_products = ["Artifacts", "PowerCLI"]


@dataclass
class Config:
    """Configuration for cache cleanup operations"""
    host: str
    base_path: str
    port: int = 22
    product: Optional[str] = None
    age_days: int = 90
    dry_run: bool = True


class CacheCleanupTool:
    """Main cache cleanup tool with SSH operations and cleanup logic"""

    def __init__(self, config: Config):
        self.__username, self.__password = CdaCacheServerRWCred.get_cred()
        self.config = config
        self.ssh_client = None
        self.sftp_client = None
        self.logger = logging.getLogger(__name__)
        self.marker_files_created = set()
        # SAFETY: Track all protected paths for double-checking before deletion
        self.protected_paths = set()
        self.access_files_found = set()

    def connect(self) -> bool:
        """Establish SSH connection"""
        try:
            self.ssh_client = paramiko.SSHClient()
            self.ssh_client.set_missing_host_key_policy(paramiko.AutoAddPolicy())

            self.logger.info(f"Connecting to {self.config.host}:{self.config.port}")
            self.ssh_client.connect(
                hostname=self.config.host,
                port=self.config.port,
                username=self.__username,
                password=self.__password,
                timeout=30,
            )

            self.sftp_client = self.ssh_client.open_sftp()
            self.logger.info("SSH connection established")
            return True

        except Exception as e:
            self.logger.error(f"SSH connection failed: {e}")
            return False

    def disconnect(self):
        """Close SSH connection"""
        if self.sftp_client:
            self.sftp_client.close()
        if self.ssh_client:
            self.ssh_client.close()
        self.logger.info("SSH connection closed")

    def path_exists(self, path: str) -> bool:
        """Check if path exists"""
        try:
            if self.sftp_client is None:
                return False
            self.sftp_client.stat(path)
            return True
        except FileNotFoundError:
            return False
        except Exception:
            return False

    def is_directory(self, path: str) -> bool:
        """Check if path is directory"""
        try:
            if self.sftp_client is None:
                return False
            file_stat = self.sftp_client.stat(path)
            if (
                file_stat
                and hasattr(file_stat, "st_mode")
                and file_stat.st_mode is not None
            ):
                return stat.S_ISDIR(file_stat.st_mode)
            return False
        except Exception:
            return False

    def list_directories(self, path: str) -> List[str]:
        """List directories in path"""
        try:
            if self.sftp_client is None:
                return []
            items = self.sftp_client.listdir(path)
            return [
                item for item in items if self.is_directory(posixpath.join(path, item))
            ]
        except Exception as e:
            self.logger.error(f"Error listing directories in {path}: {e}")
            return []

    def list_all_items(self, path: str) -> Dict[str, List[str]]:
        """List all items separated by type"""
        try:
            if self.sftp_client is None:
                return {"directories": [], "files": []}
            result = {"directories": [], "files": []}
            items = self.sftp_client.listdir(path)

            for item in items:
                item_path = posixpath.join(path, item)
                if self.is_directory(item_path):
                    result["directories"].append(item)
                else:
                    result["files"].append(item)

            return result
        except Exception as e:
            self.logger.error(f"Error listing items in {path}: {e}")
            return {"directories": [], "files": []}

    def get_file_age_days(self, path: str) -> Optional[int]:
        """Get file age in days"""
        try:
            if self.sftp_client is None:
                return None
            file_stat = self.sftp_client.stat(path)
            if (
                file_stat
                and hasattr(file_stat, "st_mtime")
                and file_stat.st_mtime is not None
            ):
                modified_time = datetime.fromtimestamp(file_stat.st_mtime)
                age = datetime.now() - modified_time
                return age.days
            return None
        except Exception:
            return None

    def remove_file(self, file_path: str) -> bool:
        """Remove a file with SAFETY checks"""
        try:
            # CRITICAL SAFETY CHECK - Never delete protected files
            if self._is_path_protected(file_path):
                self.logger.error(
                    f"SAFETY VIOLATION: Attempted to delete protected file: {file_path}"
                )
                return False

            if self.config.dry_run:
                self.logger.info(f"[DRY RUN] Would remove file: {file_path}")
                return True

            # Verify file exists before attempting deletion
            if not self.path_exists(file_path):
                self.logger.warning(f"File does not exist, skipping: {file_path}")
                return False

            if self.sftp_client is not None:
                self.sftp_client.remove(file_path)
            self.logger.info(f"Removed file: {file_path}")
            return True
        except Exception as e:
            self.logger.error(f"Failed to remove file {file_path}: {e}")
            return False

    def remove_directory(self, dir_path: str) -> bool:
        """Remove empty directory with SAFETY checks"""
        try:
            # CRITICAL SAFETY CHECK - Never delete protected directories
            if self._is_path_protected(dir_path):
                self.logger.error(
                    f"SAFETY VIOLATION: Attempted to delete protected directory: {dir_path}"
                )
                return False

            # SAFETY CHECK - Never delete base path or product directories
            if dir_path == self.config.base_path:
                self.logger.error(
                    f"SAFETY VIOLATION: Attempted to delete base path: {dir_path}"
                )
                return False

            path_parts = dir_path.split("/")
            base_parts = self.config.base_path.split("/")
            if len(path_parts) <= len(base_parts) + 1:
                self.logger.error(
                    f"SAFETY VIOLATION: Attempted to delete product directory: {dir_path}"
                )
                return False

            if self.config.dry_run:
                self.logger.info(f"[DRY RUN] Would remove directory: {dir_path}")
                return True

            if self.sftp_client is not None:
                self.sftp_client.rmdir(dir_path)
            self.logger.info(f"Removed directory: {dir_path}")
            return True
        except Exception as e:
            self.logger.error(f"Failed to remove directory {dir_path}: {e}")
            return False

    def remove_directory_recursive(self, dir_path: str) -> Dict[str, int]:
        """Remove directory and contents recursively"""
        stats = {"deleted_files": 0, "deleted_folders": 0}

        try:
            items = self.list_all_items(dir_path)

            # Remove files
            for file_name in items["files"]:
                file_path = posixpath.join(dir_path, file_name)
                if self.remove_file(file_path):
                    stats["deleted_files"] += 1

            # Remove subdirectories
            for subdir_name in items["directories"]:
                subdir_path = posixpath.join(dir_path, subdir_name)
                substats = self.remove_directory_recursive(subdir_path)
                stats["deleted_files"] += substats["deleted_files"]
                stats["deleted_folders"] += substats["deleted_folders"]

            # Remove directory itself
            if self.remove_directory(dir_path):
                stats["deleted_folders"] += 1

        except Exception as e:
            self.logger.error(f"Error in recursive removal of {dir_path}: {e}")

        return stats

    def create_marker_file(self, file_path: str, content: str = "") -> bool:
        """Create marker file"""
        try:
            if self.config.dry_run:
                self.logger.info(f"[DRY RUN] Would create marker: {file_path}")
                return True

            if self.sftp_client is not None:
                with self.sftp_client.open(file_path, "w") as f:
                    f.write(content)

            self.logger.info(f"Created marker: {file_path}")
            return True
        except Exception as e:
            self.logger.error(f"Failed to create marker {file_path}: {e}")
            return False

    def directory_is_empty(self, dir_path: str) -> bool:
        """Check if directory is empty"""
        try:
            if self.sftp_client is None:
                return False
            items = self.sftp_client.listdir(dir_path)
            return len(items) == 0
        except Exception:
            return False

    def process_product(self, product_name: str) -> Dict[str, int]:
        """Process cleanup for a single product"""
        stats = {
            "deleted_folders": 0,
            "deleted_files": 0,
            "protected_folders": 0,
            "marker_files_created": 0,
        }

        product_path = posixpath.join(self.config.base_path, product_name)
        self.logger.info(f"Processing product: {product_name}")

        # SAFETY: Clear protection tracking for THIS product only
        self.marker_files_created.clear()
        self.protected_paths.clear()
        self.access_files_found.clear()

        # SAFETY: Memory-efficient scan - build protection list for THIS product only
        self.logger.info(
            f"SAFETY: Building protection list for product: {product_name}"
        )
        self._scan_for_protection_markers(product_path)
        self.logger.info(
            f"SAFETY: Found {len(self.access_files_found)} access.txt files in {product_name}"
        )
        self.logger.info(
            f"SAFETY: Protected {len(self.protected_paths)} paths in {product_name}"
        )

        # Log sample of protected paths for verification (max 10 for memory efficiency)
        if self.protected_paths:
            sample_paths = list(self.protected_paths)[:10]
            self.logger.info(f"SAFETY: Sample protected paths: {sample_paths[:3]}...")

        # Memory usage info
        import sys

        memory_mb = sys.getsizeof(self.protected_paths) / 1024 / 1024
        self.logger.info(f"SAFETY: Protection list memory usage: {memory_mb:.2f} MB")

        # Second pass - actual cleanup with safety checks
        self._process_directory_recursive(product_path, stats)
        self._cleanup_marker_files()

        return stats

    def _scan_for_protection_markers(self, directory_path: str):
        """SAFETY: Scan entire directory tree for access.txt files and build protection list"""
        try:
            if not self.path_exists(directory_path):
                return

            # Check for access.txt in current directory
            access_file_path = posixpath.join(directory_path, "access.txt")
            if self.path_exists(access_file_path):
                self.access_files_found.add(access_file_path)
                # Protect current directory and all its children
                self._add_directory_and_children_to_protection(directory_path)
                # Protect all parent directories up to product level
                self._add_parent_directories_to_protection(directory_path)
                self.logger.info(
                    f"SAFETY: Found access.txt, protecting tree: {directory_path}"
                )

            # Recursively scan subdirectories
            items = self.list_all_items(directory_path)
            for subdir in items["directories"]:
                subdir_path = posixpath.join(directory_path, subdir)
                self._scan_for_protection_markers(subdir_path)

        except Exception as e:
            self.logger.error(f"SAFETY: Error scanning {directory_path}: {e}")

    def _add_directory_and_children_to_protection(
        self, directory_path: str, depth: int = 0
    ):
        """SAFETY: Add directory and all its children to protection list (memory-efficient)"""
        try:
            # Memory protection: Limit recursion depth to prevent memory explosion
            if depth > 50:  # Max depth for very deep directory trees
                self.logger.warning(
                    f"SAFETY: Max depth reached for protection scan: {directory_path}"
                )
                return

            self.protected_paths.add(directory_path)

            # Memory check: If protection set gets too large, switch to conservative mode
            if len(self.protected_paths) > 100000:  # 100K paths limit
                self.logger.warning(
                    f"SAFETY: Large protection set ({len(self.protected_paths)} paths), enabling conservative mode"
                )
                # In conservative mode, just protect the top-level directory
                return

            items = self.list_all_items(directory_path)
            for subdir in items["directories"]:
                subdir_path = posixpath.join(directory_path, subdir)
                self._add_directory_and_children_to_protection(subdir_path, depth + 1)

            # Only add files if we're not too deep (memory optimization)
            if depth < 10:
                for file_name in items["files"]:
                    file_path = posixpath.join(directory_path, file_name)
                    self.protected_paths.add(file_path)

        except Exception as e:
            self.logger.error(
                f"SAFETY: Error protecting children of {directory_path}: {e}"
            )

    def _add_parent_directories_to_protection(self, directory_path: str):
        """SAFETY: Add all parent directories to protection list"""
        current_path = directory_path
        while current_path != self.config.base_path and current_path != "/":
            self.protected_paths.add(current_path)
            current_path = posixpath.dirname(current_path)

    def _is_path_protected(self, path: str) -> bool:
        """SAFETY: Check if path is in protection list (optimized for large datasets)"""
        # Direct protection check (fastest)
        if path in self.protected_paths:
            return True

        # For large datasets with 100K+ paths, use optimized parent check
        if len(self.protected_paths) > 50000:
            # Check only immediate parents for performance
            parent_path = posixpath.dirname(path)
            if parent_path in self.protected_paths:
                return True
            grandparent_path = posixpath.dirname(parent_path)
            if grandparent_path in self.protected_paths:
                return True

        # Additional safety: Check for access.txt in current path (last resort)
        access_file = posixpath.join(posixpath.dirname(path), "access.txt")
        if self.path_exists(access_file):
            self.logger.warning(
                f"SAFETY: Found access.txt during deletion check: {access_file}"
            )
            return True

        return False

    def _process_directory_recursive(
        self, directory_path: str, stats: Dict[str, int], depth: int = 0
    ) -> bool:
        """Process directory recursively with depth-first approach"""
        indent = "  " * depth
        self.logger.debug(f"{indent}Processing: {directory_path}")

        try:
            if not self.path_exists(directory_path):
                return False

            # Check for access.txt protection
            access_file_path = posixpath.join(directory_path, "access.txt")
            if self.path_exists(access_file_path):
                self.logger.info(f"{indent}PROTECTED by access.txt: {directory_path}")
                stats["protected_folders"] += 1
                return True

            items = self.list_all_items(directory_path)
            subdirectories = items["directories"]
            files = items["files"]

            # Process subdirectories (depth-first)
            protected_subdirs = set()
            for subdir in subdirectories:
                subdir_path = posixpath.join(directory_path, subdir)
                is_protected = self._process_directory_recursive(
                    subdir_path, stats, depth + 1
                )
                if is_protected:
                    protected_subdirs.add(subdir)

            # If has protected children, protect this directory
            if protected_subdirs:
                self.logger.info(f"{indent}PROTECTED by children: {directory_path}")
                stats["protected_folders"] += 1
                return True

            # Check age criteria first (before hierarchy check for efficiency)
            age_days = self.get_file_age_days(directory_path)
            if age_days is not None and age_days <= self.config.age_days:
                self.logger.info(
                    f"{indent}PROTECTED by age ({age_days} days): {directory_path}"
                )
                stats["protected_folders"] += 1
                return True

            # Check if access.txt exists in parent hierarchy (only if not protected by age)
            if self._has_access_protection_in_hierarchy(directory_path):
                self.logger.info(f"{indent}PROTECTED by hierarchy: {directory_path}")
                stats["protected_folders"] += 1
                return True

            # Directory eligible for deletion
            self.logger.info(
                f"{indent}ELIGIBLE for deletion (age: {age_days} days): {directory_path}"
            )

            # Delete files
            for file_name in files:
                file_path = posixpath.join(directory_path, file_name)
                if self.remove_file(file_path):
                    stats["deleted_files"] += 1

            # Delete unprotected subdirectories
            for subdir in subdirectories:
                if subdir not in protected_subdirs:
                    subdir_path = posixpath.join(directory_path, subdir)
                    deletion_stats = self.remove_directory_recursive(subdir_path)
                    stats["deleted_files"] += deletion_stats["deleted_files"]
                    stats["deleted_folders"] += deletion_stats["deleted_folders"]

            # If directory is empty, delete it and create marker
            if self.directory_is_empty(directory_path):
                if self.remove_directory(directory_path):
                    stats["deleted_folders"] += 1

                    # Create marker in parent
                    parent_path = posixpath.dirname(directory_path)
                    if self.directory_is_empty(parent_path):
                        if parent_path != self.config.base_path:
                            marker_path = posixpath.join(parent_path, "cacheclean.txt")
                            timestamp = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
                            marker_content = f"Cleanup marker: {timestamp}\nDeleted: {posixpath.basename(directory_path)}\n"

                            if self.create_marker_file(marker_path, marker_content):
                                self.marker_files_created.add(marker_path)
                                stats["marker_files_created"] += 1
                return False

            return True

        except Exception as e:
            self.logger.error(f"{indent}Error processing {directory_path}: {e}")
            return True

    def _has_access_protection_in_hierarchy(self, directory_path: str) -> bool:
        """Check for access.txt in parent hierarchy or siblings"""
        try:
            current_path = directory_path

            while current_path != self.config.base_path:
                parent_path = posixpath.dirname(current_path)

                # Check parent for access.txt
                access_file = posixpath.join(parent_path, "access.txt")
                if self.path_exists(access_file):
                    return True

                current_path = parent_path

                # Stop at product level
                if (
                    len(current_path.split("/"))
                    <= len(self.config.base_path.split("/")) + 1
                ):
                    break

            return False
        except Exception:
            return True

    def _check_siblings_for_access(self, directory_path: str) -> bool:
        """Check if any sibling directories have access.txt"""
        try:
            parent_path = posixpath.dirname(directory_path)
            if not self.path_exists(parent_path):
                return False

            siblings = self.list_directories(parent_path)
            current_dir_name = posixpath.basename(directory_path)

            for sibling in siblings:
                if sibling != current_dir_name:
                    sibling_access = posixpath.join(parent_path, sibling, "access.txt")
                    if self.path_exists(sibling_access):
                        return True

            return False
        except Exception:
            return False

    def _cleanup_marker_files(self):
        """Clean up marker files from empty directories"""
        for marker_path in self.marker_files_created.copy():
            try:
                marker_dir = posixpath.dirname(marker_path)
                items = self.list_all_items(marker_dir)
                total_items = len(items["directories"]) + len(items["files"])

                if total_items == 1 and "cacheclean.txt" in items["files"]:
                    if self.remove_file(marker_path):
                        self.marker_files_created.remove(marker_path)
                        if self.directory_is_empty(marker_dir):
                            self.remove_directory(marker_dir)
            except Exception as e:
                self.logger.error(f"Error cleaning marker {marker_path}: {e}")

    def cleanup_empty_directories(self) -> Dict[str, int]:
        """Final cleanup of empty directories"""
        stats = {"cleaned_directories": 0, "removed_markers": 0}

        try:
            products = self.list_directories(self.config.base_path)
            products =[product for product in products if product not in exclude_products]
            for product in products:
                product_path = posixpath.join(self.config.base_path, product)
                if not posixpath.islink(product_path):
                    product_stats = self._cleanup_empty_directories_recursive(product_path)
                    stats["cleaned_directories"] += product_stats["cleaned_directories"]
                    stats["removed_markers"] += product_stats["removed_markers"]
        except Exception as e:
            self.logger.error(f"Error in final cleanup: {e}")

        return stats

    def _cleanup_empty_directories_recursive(
        self, directory_path: str
    ) -> Dict[str, int]:
        """Recursively clean empty directories"""
        stats = {"cleaned_directories": 0, "removed_markers": 0}

        try:
            if not self.path_exists(directory_path):
                return stats

            items = self.list_all_items(directory_path)

            # Process subdirectories first
            for subdir in items["directories"]:
                subdir_path = posixpath.join(directory_path, subdir)
                substats = self._cleanup_empty_directories_recursive(subdir_path)
                stats["cleaned_directories"] += substats["cleaned_directories"]
                stats["removed_markers"] += substats["removed_markers"]

            # Remove marker files
            current_items = self.list_all_items(directory_path)
            for file_name in current_items["files"]:
                if file_name == "cacheclean.txt":
                    marker_path = posixpath.join(directory_path, file_name)
                    if self.remove_file(marker_path):
                        stats["removed_markers"] += 1

            # Remove empty directory (but not product directories or base path)
            final_items = self.list_all_items(directory_path)
            if not final_items["directories"] and not final_items["files"]:
                if directory_path != self.config.base_path:
                    # Don't delete direct product directories (only their subdirectories)
                    path_parts = directory_path.split("/")
                    base_parts = self.config.base_path.split("/")
                    # Only delete if it's deeper than base_path/product_name level
                    if len(path_parts) > len(base_parts) + 1:
                        if self.remove_directory(directory_path):
                            stats["cleaned_directories"] += 1

        except Exception as e:
            self.logger.error(f"Error cleaning empty directory {directory_path}: {e}")

        return stats


def setup_logging(log_level="INFO"):
    """Setup logging configuration"""
    log_format = "%(asctime)s - %(levelname)s - %(message)s"

    #ensure Logs dir exists
    log_dir = "Logs"
    os.makedirs(log_dir, exist_ok=True)
    log_file = os.path.join(log_dir, f"cache_cleanup_{datetime.now().strftime('%Y%m%d_%H%M%S')}.log")
    logging.basicConfig(
        level=getattr(logging, log_level.upper()),
        format=log_format,
        handlers=[
            logging.StreamHandler(sys.stdout),
            logging.FileHandler(log_file),
        ],
    )


def main():
    parser = argparse.ArgumentParser(
        description="Cache Server Cleanup Tool - Consolidated Version",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
Examples:
  python cachecleanup.py --env stage --dry-run
  python cachecleanup.py --env prod --dry-run
  python cachecleanup.py --env stage --delete
  python cachecleanup.py --env stage --product abc --delete
  python cachecleanup.py --env stage --product abc --age-days 120 --delete
        """,
    )

    parser.add_argument("--product", required=False, help="Specific product to clean")
    parser.add_argument(
        "--age-days", required=False, type=int, default=90, help="Age threshold in days (default: 90)"
    )

    # Operation mode
    mode_group = parser.add_mutually_exclusive_group(required=True)
    mode_group.add_argument('--dry-run', action='store_true',
                            help='Preview without making changes')
    mode_group.add_argument('--delete', action='store_true',
                            help='Execute cleanup operations')


    parser.add_argument(
        "--env",
        choices=["stage", "prod"],
        required=False,
        help="Environment",
        default="stage",
    )

    # Logging
    parser.add_argument(
        "--log-level",
        choices=["DEBUG", "INFO", "WARNING", "ERROR"],
        default="INFO",
        help="Logging level",
    )

    args = parser.parse_args()

    # Setup logging
    setup_logging(args.log_level)
    logger = logging.getLogger(__name__)
    servers = {"stage": "10.17.176.32", "prod": "10.17.178.32"}
    base_paths = {"stage": "/mnt/cachestg/Artifacts", "prod": "/mnt/cache01/Artifacts"}
    if (args.env not in servers) or (args.env not in base_paths):
        raise ValueError("Invalid environment. Use 'stage' or 'prod'")

    # Create configuration
    config = Config(
        host=servers[args.env],
        base_path=base_paths[args.env],
        product=args.product,
        age_days=args.age_days,
        dry_run=args.dry_run,
    )

    logger.info("Starting cache cleanup tool")
    logger.info(f"Mode: {'DRY RUN' if args.dry_run else 'DELETE'}")
    logger.info(f"Target: {config.host}")
    logger.info(f"Base path: {config.base_path}")
    if args.product:
        logger.info(f"Product: {args.product}")
    logger.info(f"Age threshold: {args.age_days} days")

    cleanup_tool = None
    try:
        # Initialize cleanup tool
        cleanup_tool = CacheCleanupTool(config)

        if not cleanup_tool.connect():
            logger.error("Failed to establish SSH connection")
            sys.exit(1)

        # Verify base path exists
        if not cleanup_tool.path_exists(config.base_path):
            logger.error(f"Base path does not exist: {config.base_path}")
            sys.exit(1)

        # Get products to process
        if config.product:
            product_path = posixpath.join(config.base_path, config.product)
            if cleanup_tool.path_exists(product_path):
                products_to_process = [config.product]
            else:
                logger.error(f"Product does not exist: {config.product}")
                sys.exit(1)
        else:
            products_to_process = cleanup_tool.list_directories(config.base_path)
            products_to_process =[product for product in products_to_process if product not in exclude_products]
            logger.info(f"Found {len(products_to_process)} products")

        # Process each product
        total_stats = {"deleted_folders": 0, "deleted_files": 0, "protected_folders": 0}

        for product in products_to_process:
            logger.info(f"Processing product: {product}")

            try:
                stats = cleanup_tool.process_product(product)
                for key in total_stats:
                    total_stats[key] += stats[key]

                logger.info(f"Product {product} completed:")
                logger.info(f"  Deleted folders: {stats['deleted_folders']}")
                logger.info(f"  Deleted files: {stats['deleted_files']}")
                logger.info(f"  Protected folders: {stats['protected_folders']}")

            except Exception as e:
                logger.error(f"Error processing product {product}: {e}")
                continue

        # Final cleanup
        logger.info("Final empty directory cleanup")
        empty_stats = cleanup_tool.cleanup_empty_directories()

        # Summary
        logger.info("=" * 50)
        logger.info("CLEANUP SUMMARY")
        logger.info("=" * 50)
        logger.info(f"Mode: {'DRY RUN' if config.dry_run else 'DELETE'}")
        logger.info(f"Products processed: {len(products_to_process)}")
        logger.info(f"Total deleted folders: {total_stats['deleted_folders']}")
        logger.info(f"Total deleted files: {total_stats['deleted_files']}")
        logger.info(f"Total protected folders: {total_stats['protected_folders']}")
        logger.info(f"Empty directories cleaned: {empty_stats['cleaned_directories']}")
        logger.info(f"Marker files removed: {empty_stats['removed_markers']}")

        if config.dry_run:
            logger.info("Note: This was a dry run. No changes were made.")

    except KeyboardInterrupt:
        logger.info("Operation interrupted by user")
        sys.exit(1)
    except Exception as e:
        logger.error(f"Unexpected error: {e}")
        sys.exit(1)
    finally:
        if "cleanup_tool" in locals() and cleanup_tool is not None:
            cleanup_tool.disconnect()


if __name__ == "__main__":
    main()
