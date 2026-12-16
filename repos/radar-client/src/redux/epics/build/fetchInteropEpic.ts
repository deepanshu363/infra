import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_INTEROP,
  FETCH_BUILD_INTEROP_FULFILLED,
  FETCH_BUILD_INTEROP_REJECTED,
} from '../../slices/build';

export const fetchInteropEpic = ajaxGetEpicFactory(
  (payload: number) => `InterOp/InterOpTestResults?BuildRecordId=${payload}`,
  FETCH_BUILD_INTEROP,
  FETCH_BUILD_INTEROP_FULFILLED,
  FETCH_BUILD_INTEROP_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
