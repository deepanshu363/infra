import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { toastEpics } from './toastEpics';
import {
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
} from '../../slices/notifications';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ UPDATE_NOTIFICATION }),
  createSuccessToastTest({ UPDATE_NOTIFICATION_FULFILLED }, 'notification', 'updated'),
  createErrorToastTest({ UPDATE_NOTIFICATION_REJECTED }, 'notification', 'updating'),
]);
