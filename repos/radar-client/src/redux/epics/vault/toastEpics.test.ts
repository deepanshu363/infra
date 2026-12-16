import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { toastEpics } from './toastEpics';
import {
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
} from '../../slices/vault';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ CREATE_CREDENTIAL }),
  createSuccessToastTest({ CREATE_CREDENTIAL_FULFILLED }, 'credential', 'created'),
  createErrorToastTest({ CREATE_CREDENTIAL_REJECTED }, 'credential', 'creating'),
  createCloseAllToastsTest({ DELETE_CREDENTIAL }),
  createSuccessToastTest({ DELETE_CREDENTIAL_FULFILLED }, 'credential', 'deleted'),
  createErrorToastTest({ DELETE_CREDENTIAL_REJECTED }, 'credential', 'deleting'),
  createCloseAllToastsTest({ UPDATE_CREDENTIAL }),
  createSuccessToastTest({ UPDATE_CREDENTIAL_FULFILLED }, 'credential', 'updated'),
  createErrorToastTest({ UPDATE_CREDENTIAL_REJECTED }, 'credential', 'updating'),
]);
