import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_COVERAGE,
  FETCH_BUILD_COVERAGE_FULFILLED,
  FETCH_BUILD_COVERAGE_REJECTED,
} from '../../slices/build';

export const fetchCoverageEpic = ajaxGetEpicFactory(
  (payload: number) => `CodeCoverage/CodeCoverageResults?BuildRecordId=${payload}`,
  FETCH_BUILD_COVERAGE,
  FETCH_BUILD_COVERAGE_FULFILLED,
  FETCH_BUILD_COVERAGE_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
