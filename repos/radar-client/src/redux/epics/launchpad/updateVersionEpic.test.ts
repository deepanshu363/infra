import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
} from '../../slices/launchpad';
import { updateVersionEpic, UPDATE_VERSION_API } from './updateVersionEpic';

ajaxPostEpicTester(
  { updateVersionEpic },
  UPDATE_VERSION_API,
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
  CANCEL,
  [
    {
      state: { launchpad: { version: 'DUMMY' } },
      mapped: 'DUMMY',
    },
  ],
);
