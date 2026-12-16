import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import {
  CREATE_JOB,
  CREATE_JOB_FULFILLED,
  CREATE_JOB_REJECTED,
  DELETE_JOB,
  DELETE_JOB_FULFILLED,
  DELETE_JOB_REJECTED,
  UPDATE_JOB,
  UPDATE_JOB_FULFILLED,
  UPDATE_JOB_REJECTED,
} from '../../slices/jobs';
import { toastEpics } from './toastEpics';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ CREATE_JOB }),
  createSuccessToastTest({ CREATE_JOB_FULFILLED }, 'job', 'created'),
  createErrorToastTest({ CREATE_JOB_REJECTED }, 'job', 'creating'),
  createCloseAllToastsTest({ DELETE_JOB }),
  createSuccessToastTest({ DELETE_JOB_FULFILLED }, 'job', 'deleted'),
  createErrorToastTest({ DELETE_JOB_REJECTED }, 'job', 'deleting'),
  createCloseAllToastsTest({ UPDATE_JOB }),
  createSuccessToastTest({ UPDATE_JOB_FULFILLED }, 'job', 'updated'),
  createErrorToastTest({ UPDATE_JOB_REJECTED }, 'job', 'updating'),
]);
