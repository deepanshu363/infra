import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_QWIETAI,
  FETCH_BUILD_QWIETAI_FULFILLED,
  FETCH_BUILD_QWIETAI_REJECTED,
} from '../../slices/build';

export const fetchQwietAiEpic = ajaxGetEpicFactory(
  (payload: number) => `QwietAi/Scans?BuildRecordId=${payload}`,
  FETCH_BUILD_QWIETAI,
  FETCH_BUILD_QWIETAI_FULFILLED,
  FETCH_BUILD_QWIETAI_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
