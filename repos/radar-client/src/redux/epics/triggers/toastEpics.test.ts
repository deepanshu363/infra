import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { toastEpics } from './toastEpics';
import {
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
} from '../../slices/triggers';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ CREATE_TRIGGER }),
  createSuccessToastTest({ CREATE_TRIGGER_FULFILLED }, 'trigger', 'created'),
  createErrorToastTest({ CREATE_TRIGGER_REJECTED }, 'trigger', 'creating'),
  createCloseAllToastsTest({ DELETE_TRIGGER }),
  createSuccessToastTest({ DELETE_TRIGGER_FULFILLED }, 'trigger', 'deleted'),
  createErrorToastTest({ DELETE_TRIGGER_REJECTED }, 'trigger', 'deleting'),
  createCloseAllToastsTest({ UPDATE_TRIGGER }),
  createSuccessToastTest({ UPDATE_TRIGGER_FULFILLED }, 'trigger', 'updated'),
  createErrorToastTest({ UPDATE_TRIGGER_REJECTED }, 'trigger', 'updating'),
]);
