import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { toastEpics } from './toastEpics';
import {
  RESCHEDULE_AV_SCAN,
  RESCHEDULE_AV_SCAN_FULFILLED,
  RESCHEDULE_AV_SCAN_REJECTED,
  RETAIN,
  UPDATE_MILESTONE,
  UPDATE_MILESTONE_FULFILLED,
  UPDATE_MILESTONE_REJECTED,
} from '../../slices/build';
import { TOAST_SUCCESS } from '../../slices/toast';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ RETAIN }),
  createCloseAllToastsTest({ UPDATE_MILESTONE }),
  createSuccessToastTest({ UPDATE_MILESTONE_FULFILLED }, 'build', 'updated'),
  createErrorToastTest({ UPDATE_MILESTONE_REJECTED }, 'build', 'updating'),
  createCloseAllToastsTest({ RESCHEDULE_AV_SCAN }),
  {
    name: 'RESCHEDULE_AV_SCAN_FULFILLED to TOAST_SUCCESS',
    hot: ['a', { a: RESCHEDULE_AV_SCAN_FULFILLED() }],
    output: [
      'a',
      { a: TOAST_SUCCESS({ title: 'The av scan has been re-scheduled for the selected build.' }) },
    ],
  },
  createErrorToastTest({ RESCHEDULE_AV_SCAN_REJECTED }, 'build', 're-scheduling the av scan for'),
]);
