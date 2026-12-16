ad_addr: ${master_ip}
cidr_v: 10.244.0.0/16

master_ports:
- "6443/tcp"
- "2379-2380/tcp"
- "10250-10252/tcp"
- "8285/udp"
- "8472/udp"

worker_ports:
- "10250/tcp"
- "8285/udp"
- "8472/udp"
- "30000-32767/tcp"

remove_nodes:

proxy_env:
  http_proxy: http://proxy.ess.gslb.entsec.com:9090
  https_proxy: http://proxy.ess.gslb.entsec.com:9090
  no_proxy: "${master_ip}"
  NO_PROXY: "${master_ip}"

token_file: ../../join_token

redhat_activation_key: %REDHAT_ACTIVATION_KEY%
redhat_org_id: %REDHAT_ORG_ID%

dev: /dev/sda
centos_vg_name: cs
rhel_vg_name: rhel
lv_name: root
