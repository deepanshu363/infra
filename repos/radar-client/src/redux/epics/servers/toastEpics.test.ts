import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import {
  DESTROY_SERVER,
  DESTROY_SERVER_FULFILLED,
  DESTROY_SERVER_REJECTED,
  DESTROY_SERVERS,
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVERS_REJECTED,
  PROVISION_SERVER,
  PROVISION_SERVER_FULFILLED,
  PROVISION_SERVER_REJECTED,
  PROVISION_SERVERS,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVERS_REJECTED,
  REBOOT_SERVER,
  REBOOT_SERVER_FULFILLED,
  REBOOT_SERVER_REJECTED,
  REBOOT_SERVERS,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVERS_REJECTED,
  RECONFIGURE_SERVER,
  RECONFIGURE_SERVER_FULFILLED,
  RECONFIGURE_SERVER_REJECTED,
  RECONFIGURE_SERVERS,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVERS_REJECTED,
} from '../../slices/servers';
import { toastEpics } from './toastEpics';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ DESTROY_SERVER }),
  createSuccessToastTest({ DESTROY_SERVER_FULFILLED }, 'server', 'scheduled for destruction'),
  createErrorToastTest({ DESTROY_SERVER_REJECTED }, 'server', 'destroying'),
  createCloseAllToastsTest({ DESTROY_SERVERS }),
  createSuccessToastTest(
    { DESTROY_SERVERS_FULFILLED },
    'servers',
    'scheduled for destruction',
    true,
  ),
  createErrorToastTest({ DESTROY_SERVERS_REJECTED }, 'servers', 'destroying'),
  createCloseAllToastsTest({ PROVISION_SERVER }),
  createSuccessToastTest({ PROVISION_SERVER_FULFILLED }, 'server', 'scheduled for provisioning'),
  createErrorToastTest({ PROVISION_SERVER_REJECTED }, 'server', 'provisioning'),
  createCloseAllToastsTest({ PROVISION_SERVERS }),
  createSuccessToastTest(
    { PROVISION_SERVERS_FULFILLED },
    'servers',
    'scheduled for provisioning',
    true,
  ),
  createErrorToastTest({ PROVISION_SERVERS_REJECTED }, 'servers', 'provisioning'),
  createCloseAllToastsTest({ REBOOT_SERVER }),
  createSuccessToastTest({ REBOOT_SERVER_FULFILLED }, 'server', 'scheduled for reboot'),
  createErrorToastTest({ REBOOT_SERVER_REJECTED }, 'server', 'rebooting'),
  createCloseAllToastsTest({ REBOOT_SERVERS }),
  createSuccessToastTest({ REBOOT_SERVERS_FULFILLED }, 'servers', 'scheduled for reboot', true),
  createErrorToastTest({ REBOOT_SERVERS_REJECTED }, 'servers', 'rebooting'),
  createCloseAllToastsTest({ RECONFIGURE_SERVER }),
  createSuccessToastTest(
    { RECONFIGURE_SERVER_FULFILLED },
    'server',
    'scheduled for reconfiguration',
  ),
  createErrorToastTest({ RECONFIGURE_SERVER_REJECTED }, 'server', 'reconfiguring'),
  createCloseAllToastsTest({ RECONFIGURE_SERVERS }),
  createSuccessToastTest(
    { RECONFIGURE_SERVERS_FULFILLED },
    'servers',
    'scheduled for reconfiguration',
    true,
  ),
  createErrorToastTest({ RECONFIGURE_SERVERS_REJECTED }, 'servers', 'reconfiguring'),
]);
