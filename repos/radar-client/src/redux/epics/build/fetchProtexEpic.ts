import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_PROTEX,
  FETCH_BUILD_PROTEX_FULFILLED,
  FETCH_BUILD_PROTEX_REJECTED,
} from '../../slices/build';

export const fetchProtexEpic = ajaxGetEpicFactory(
  (payload: number) => `Protex/ProtexResults?BuildRecordId=${payload}`,
  FETCH_BUILD_PROTEX,
  FETCH_BUILD_PROTEX_FULFILLED,
  FETCH_BUILD_PROTEX_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
