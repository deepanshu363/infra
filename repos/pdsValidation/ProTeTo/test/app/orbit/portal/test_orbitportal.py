__copyright__ = "Copyright 2020, McAfee"
__author__ = "Munichandra_Yadam@McAfee.com"

from lib.orbit.portal.portal import OrbitPortal
from test.app.orbit.config.orbit_portal_cred import OrbitPortalCred
from time import sleep

username, password = OrbitPortalCred.get_cred()
orb_obj = OrbitPortal(username, password, environment='Staging', headless=False)

sleep(3)
orb_obj.logout()
sleep(2)
orb_obj.close()
