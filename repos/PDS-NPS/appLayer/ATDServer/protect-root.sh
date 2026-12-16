#!/bin/bash
# vi: set ai ts=4 sw=4 nu :
# a script to protect the root login user
#
#
myname=${0##*/}

function lock_password
{
   awk -F: "{if (\$1 == \"$1\")"'{
        printf("%s:!!:%s:%s:%s:%s:%s:%s:%s\n", $1, $3, $4, $5, $6, $7, $8, $9);
        } else {
        printf("%s\n", $0);
        }}' /etc/shadow > /etc/shadow-
	if [ $? -eq 0 ]; then
		mv /etc/shadow- /etc/shadow
		chmod 400 /etc/shadow
	fi
}

function unpack_data
{

   match=$(grep --text --line-number '^---- cut here ----$' $0 | cut -d ':' -f 1)
   data_start=$(( match + 1))

   pass_hash=$(tail -n +$data_start $0 | python -c 'from codecs import decode;import sys;import uu;line = sys.stdin.read(); data = decode(line, "base-64"); print data;')

   echo $pass_hash
}

function set_password 
{
   user=$1
   # awk -F: "/$user/"'{ print $2;}' /etc/shadow_reset > /run/tmppass
   unpack_data > /run/tmppass
   awk -F: 'BEGIN {getline upass<"/run/tmppass";}'"{if (\$1 == \"$user\")"'{
        printf("%s:%s:%s:%s:%s:%s:%s:%s:%s\n", $1, upass, $3, $4, $5, $6, $7, $8, $9);
        } else {
        printf("%s\n", $0);
        }}' /etc/shadow > /etc/shadow-
	if [ $? -eq 0 ]; then
		mv /etc/shadow- /etc/shadow
		chmod 400 /etc/shadow
	fi
	rm -f /run/tmppass
}

if [ -r /opt/amas/config/.allowroot ]; then
	if [ -r /opt/amas/config/autoatd.conf ]; then
		. /opt/amas/config/autoatd.conf
		if [ "$ATD_ENABLE_ROOT" = "yes" ]; then
			if [ -n "$ATD_ROOTPWH" ]; then
				usermod --password $ATD_ROOTPWH  root
				logger -t $myname -- "Root password set by autoatd"
			fi
			logger -t $myname -- "Root login set by autoatd"
			/usr/bin/chsh -s /bin/bash
			/usr/bin/chage -E -1 root
			sed -i 's/[ #]*PermitRootLogin .*/PermitRootLogin yes/' /etc/ssh/sshd_config
		else
			logger -t $myname -- "Root login disabled by autoatd"
			/usr/bin/chsh -s /sbin/nologin
			lock_password root
			sed -i 's/[ #]*PermitRootLogin .*/PermitRootLogin no/' /etc/ssh/sshd_config
		fi
	else
		logger -t $myname -- "Root login enabled"
		/usr/bin/chsh -s /bin/bash
		/usr/bin/chage -E -1 root
		sed -i 's/[ #]*PermitRootLogin .*/PermitRootLogin yes/' /etc/ssh/sshd_config
		set_password root
	fi
else
	logger -t $myname -- "Root login disabled"
	/usr/bin/chsh -s /sbin/nologin
	lock_password root
	sed -i 's/[ #]*PermitRootLogin .*/PermitRootLogin no/' /etc/ssh/sshd_config
fi

# always disable the lb users password
lock_password lb

exit 0;
---- cut here ----
JDYkcHhvcVVmYlMkT0dRdDJneUh6RFVFOTR6QW9maWFWZE9oSFFCajltdWl3
REtUWkFkUUUvdWNrUjdqNHRJNTNrd3pOQjhENVRrUmdELi5wLkEwb1BOZC9h
MWNBL0xSQi4=
