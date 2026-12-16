#!/bin/bash

# abort on errors
set -e
# create new partition 'n', with all defaults (5 newlines)
# change partition type 't', defaults to new partition (2 newlines)
# set partition type '8e', LVM (1 newline)
# write changes to disk 'w' (1 newline)
echo -e 'n\n\n\n\n\nt\n\n8e\nw\n' | fdisk /dev/sda || true
# tell the kernel to re-read the partition table
partprobe
# create a new physical volume using /dev/sda4
pvcreate /dev/sda4
# add the physical volume /dev/sda4 to volume group "centos"
vgextend cs /dev/sda4
# extend the logical volume "centos-root"
# to use 100% of the available free space
lvextend -l 100%FREE /dev/mapper/cs-root
# grow the xsf partition to use all the new
# disk space from the logical volume
xfs_growfs /
