import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_RECORD,
  FETCH_BUILD_RECORD_FULFILLED,
  FETCH_BUILD_RECORD_REJECTED,
} from '../../slices/build';

export const fetchRecordEpic = ajaxGetEpicFactory(
  (payload: number) => `Build/BuildRecord?BuildRecordId=${payload}`,
  FETCH_BUILD_RECORD,
  FETCH_BUILD_RECORD_FULFILLED,
  FETCH_BUILD_RECORD_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
