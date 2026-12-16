#!/bin/bash
allRet=0

isCentOSSix=$(uname -a | grep -i "cent" | grep -i "2\.6\.32" | wc -l)
isCentOSSeven=$(uname -a | grep -i "cent" | grep -i "3\.10" | wc -l)
isSuseFifteenSP5=$(uname -a | grep -i "suse15sp5" | wc -l)
isSuseEleven=$(uname -a | grep -i "suse" | grep -i "3\.0\." | wc -l)
isSuseTwelve=$(uname -a | grep -i "suse" | grep -i "4\.4\." | wc -l)
isSuseFifteen=$(uname -a | grep -i "suse15" | wc -l)
isFedoraWorkstationThirtyx=$(uname -a | grep -i "fedw3" | wc -l)
isFedoraServerThirtyx=$(uname -a | grep -i "feds3" | wc -l)
isSuseTwelveSP5=$(uname -a | grep -i "suse12sp5" | wc -l)
isUbuntu=$(uname -a | grep -i "ubuntu" | wc -l)

echo "isCentOSSix = ${isCentOSSix}"
echo "isCentOSSeven = ${isCentOSSeven}"
echo "isSuseFifteenSP5 = ${isSuseFifteenSP5}"
echo "isSuseEleven = ${isSuseEleven}"
echo "isSuseTwelve = ${isSuseTwelve}"
echo "isSuseFifteen = ${isSuseFifteen}"
echo "isSuseTwelveSP5 = ${isSuseTwelveSP5}"
echo "isFedoraWorkstationThirtyx = ${isFedoraWorkstationThirtyx}"
echo "isFedoraServerThirtyx = ${isFedoraServerThirtyx}"
echo "isUbuntu = ${isUbuntu}"

if [[ $isCentOSSeven -eq 1 || $isSuseFifteen -eq 1 || $isFedoraWorkstationThirtyx -eq 1 || $isFedoraServerThirtyx -eq 1 ]]; then
    # CentOS 7 & Suse15 is special

    firewall-cmd --permanent --zone=public --add-port=9092/tcp
    firewall-cmd --permanent --zone=public --add-port=22/tcp
    # MA communications port
    firewall-cmd --permanent --zone=public --add-port=8081/tcp
	if [[ $isSuseFifteen -eq 1 || $isFedoraWorkstationThirtyx -eq 1 || $isFedoraServerThirtyx -eq 1 ]]; then
		default_zone=$(firewall-cmd --get-default-zone)
		firewall-cmd --permanent --zone=$default_zone --add-port=8081/tcp
	fi
    if [[ $isSuseFifteenSP5 -eq 1 ]]; then
        sudo zypper install -y iptables
    fi

elif [[ $isSuseEleven -eq 1 || $isSuseTwelve -eq 1 || $isSuseTwelveSP5 -eq 1 ]]; then
    # So is Suse 11SP4 and Suse 12 SP3
    echo "fw_custom_before_antispoofing() {" > /etc/sysconfig/scripts/SuSEfirewall2-cda

    # The numbers after INPUT matter here.
    # If they are too big (eg: they do not start at one) then /sbin/SuSEfirewall2 chokes on the custom rules
    echo "iptables -I INPUT 1 -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 9092 -j ACCEPT" >> /etc/sysconfig/scripts/SuSEfirewall2-cda
    echo "iptables -I INPUT 2 -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 22 -j ACCEPT" >> /etc/sysconfig/scripts/SuSEfirewall2-cda
    # MA communications port
    echo "iptables -I INPUT 3 -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 8081 -j ACCEPT" >> /etc/sysconfig/scripts/SuSEfirewall2-cda
    echo "}" >> /etc/sysconfig/scripts/SuSEfirewall2-cda
else
    ufw status 2> /dev/null
    ret=$?
    if [[ $ret -eq 0 ]]; then
        # We have ufw... so use it
        ufw allow 9092/tcp
        ufw allow 22/tcp
        # MA communications port
        ufw allow 8081/tcp
    else
        # Everything else is done with iptables now...

        # Check for the rule
        iptables -C INPUT -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 9092 -j ACCEPT 2> /dev/null
        ret=$?
        if [[ $ret -ne 0 ]]; then
            # Add the rule
            iptables -I INPUT 1 -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 9092 -j ACCEPT
            allRet=$((allRet+$?))
        fi
        #allRet=$((allRet+$?))

        # Check for the rule
        iptables -C INPUT -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 22 -j ACCEPT 2> /dev/null
        ret=$?
        if [[ $ret -ne 0 ]]; then
            # Add the rule
            iptables -I INPUT 2 -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 22 -j ACCEPT
            allRet=$((allRet+$?))
        fi
        #allRet=$((allRet+$?))

        # MA communications port
        iptables -C INPUT -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 8081 -j ACCEPT 2> /dev/null
        ret=$?
        if [[ $ret -ne 0 ]]; then
            # Add the rule
            iptables -I INPUT 3 -p tcp -m state --state NEW,ESTABLISHED -m tcp --dport 8081 -j ACCEPT
            allRet=$((allRet+$?))
        fi

        iptables --list
    fi
fi

if [[ $isCentOSSix -eq 1 ]]; then
    # Save CentOS 6
    /etc/init.d/iptables save
    #/etc/init.d/iptables restart
fi

if [[ $isUbuntu -eq 1 ]]; then
    # Save Ubuntu 1*.**
    echo 'y' | ufw enable
    ufw status verbose
fi

if [[ $isCentOSSeven -eq 1 || $isSuseFifteen -eq 1 || $isFedoraWorkstationThirtyx -eq 1 || $isFedoraServerThirtyx -eq 1 ]]; then
    # Save CentOS 7/SUSE 15
    firewall-cmd --reload
fi

if [[ $isSuseEleven -eq 1 || $isSuseTwelve -eq 1 || $isSuseTwelveSP5 -eq 1 ]]; then
    # Save SuSE
    sed -i 's/FW_CONFIGURATIONS_EXT=""/FW_CONFIGURATIONS_EXT="sshd"/g' /etc/sysconfig/SuSEfirewall2
    sed -i 's#FW_CUSTOMRULES=""#FW_CUSTOMRULES="/etc/sysconfig/scripts/SuSEfirewall2-cda"#g' /etc/sysconfig/SuSEfirewall2
    /sbin/SuSEfirewall2 on
    #/sbin/SuSEfirewall2 start
fi

# No need to keep running this.. since we are in a CleanLab now
#cronTabLine='*/1  *  *  *  *  root  /opt/Interop/setup-cda-firewall.sh'
#echo "cronTabLine = ${cronTabLine}"
#numLines=$(grep -Fc "${cronTabLine}" /etc/crontab)
#echo "numLines = ${numLines}"
#if [[ $numLines -eq 0 ]]; then
#    echo "Adding crontab line to /etc/crontab"
#    echo "${cronTabLine}" >> /etc/crontab
#fi

# Exit accordingly
exit $allRet

