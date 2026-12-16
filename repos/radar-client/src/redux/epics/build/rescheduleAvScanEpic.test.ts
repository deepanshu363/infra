import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  RESCHEDULE_AV_SCAN,
  RESCHEDULE_AV_SCAN_FULFILLED,
  RESCHEDULE_AV_SCAN_REJECTED,
} from '../../slices/build';
import { rescheduleAvScanEpic, RESCHEDULE_AV_SCAN_API } from './rescheduleAvScanEpic';

ajaxPostEpicTester(
  { rescheduleAvScanEpic },
  RESCHEDULE_AV_SCAN_API,
  RESCHEDULE_AV_SCAN,
  RESCHEDULE_AV_SCAN_FULFILLED,
  RESCHEDULE_AV_SCAN_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: { BuildRecordId: 123 },
    },
  ],
);
