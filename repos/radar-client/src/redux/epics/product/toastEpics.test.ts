import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import {
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
} from '../../slices/product';
import { toastEpics } from './toastEpics';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ TOGGLE_FAVORITE }),
  createSuccessToastTest({ TOGGLE_FAVORITE_FULFILLED }, 'product', 'updated'),
  createErrorToastTest({ TOGGLE_FAVORITE_REJECTED }, 'product', 'updating'),
]);
