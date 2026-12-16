cda_environment = "staging"
linux_hotspares = {
    'Orbit - Hotspare - centos7-orbit' : 35257,
    'Orbit - Hotspare - linux-centos6x64-orbit-cm': 35245,
    'Orbit - Hotspare - linux-centos7x64-orbit-image-builder': 35246,
    'Orbit - Hotspare - paa-orbit': 38308
}

osx_hotspares = {
    'Orbit - Hotspare - osx10p11-mar-orbit': 35249,
    'Orbit - Hotspare - osx10p13-x10-orbit': 35248,
    'Orbit - Hotspare - osx10p13-x10-paagent-latest-orbit' : 38307,
    'Orbit - Hotspare - osx10p145-ma-orbit': 35262,
    'Orbit - Hotspare - osx10p14-x10-ens-orbit': 35261,
    'Orbit - Hotspare - osx10p14-x10-infra-orbit': 35252,
    'Orbit - Hotspare - osx10p14-x10-orbit': 35258,
    'Orbit - Hotspare - osx10p15-x10-orbit': 35263,
    'Orbit - Hotspare - osx10p9-ma-orbit': 35260,
    'Orbit - Hotspare - osx11p23-x11-orbit' : 39189
}

windows_hotspares = {
    'Orbit - HotSpare - w10-echelon-orbit': 28988,
    'Orbit - HotSpare - w10-latest-orbit': 28990,
    'Orbit - HotSpare - w10-orbit': 28992,
    'Orbit - HotSpare - w2k12-latest-orbit': 28993,
    'Orbit - HotSpare - w2k16-bfa-orbit': 28997,
    'Orbit - HotSpare - w2k16-ELVHLKSIGN-orbit': 34528,
    'Orbit - HotSpare - w2k16-latest-orbit': 28998,
    'Orbit - HotSpare - w2k16-orbit': 28987,
    'Orbit - HotSpare - w2k8-gs-orbit': 28996,
    'Orbit - HotSpare - w2k8-latest-orbit': 28986,
    'Orbit - HotSpare - w2k8-mar-orbit': 28995,
    'Orbit - HotSpare - w2k8-movemp-orbit': 28994,
    'Orbit - HotSpare - w2k8-orbit': 28989,
}

configs = {**linux_hotspares, **osx_hotspares, **windows_hotspares}
