import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  RESCHEDULE_AV_SCAN,
  RESCHEDULE_AV_SCAN_FULFILLED,
  RESCHEDULE_AV_SCAN_REJECTED,
} from '../../slices/build';

export const RESCHEDULE_AV_SCAN_API: Api = {
  action: 're-schedule',
  controller: 'build',
  method: 'rescheduleavscan',
};

export const rescheduleAvScanEpic = ajaxPostEpicFactory(
  RESCHEDULE_AV_SCAN_API,
  RESCHEDULE_AV_SCAN,
  RESCHEDULE_AV_SCAN_FULFILLED,
  RESCHEDULE_AV_SCAN_REJECTED,
  CANCEL,
  (_, state) => ({ BuildRecordId: state.build.report.data.BuildRecordID }),
);
