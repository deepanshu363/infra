import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_VERDIR,
  FETCH_BUILD_VERDIR_FULFILLED,
  FETCH_BUILD_VERDIR_REJECTED,
} from '../../slices/build';

export const fetchVerdirEpic = ajaxGetEpicFactory(
  (payload: number) => `VerDir/VerDirResults?BuildRecordId=${payload}`,
  FETCH_BUILD_VERDIR,
  FETCH_BUILD_VERDIR_FULFILLED,
  FETCH_BUILD_VERDIR_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
  response => response[0],
);
