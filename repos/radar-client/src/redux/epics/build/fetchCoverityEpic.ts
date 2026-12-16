import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_COVERITY,
  FETCH_BUILD_COVERITY_FULFILLED,
  FETCH_BUILD_COVERITY_REJECTED,
} from '../../slices/build';

export const fetchCoverityEpic = ajaxGetEpicFactory(
  (payload: number) => `Coverity/CoverityResults?BuildRecordId=${payload}`,
  FETCH_BUILD_COVERITY,
  FETCH_BUILD_COVERITY_FULFILLED,
  FETCH_BUILD_COVERITY_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
