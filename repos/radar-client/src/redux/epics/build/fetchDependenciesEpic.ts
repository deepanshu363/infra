import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_DEPENDENCIES,
  FETCH_BUILD_DEPENDENCIES_FULFILLED,
  FETCH_BUILD_DEPENDENCIES_REJECTED,
} from '../../slices/build';

export const fetchDependenciesEpic = ajaxGetEpicFactory(
  (payload: number) => `Bom/BuildDependencyTable?BuildRecordId=${payload}`,
  FETCH_BUILD_DEPENDENCIES,
  FETCH_BUILD_DEPENDENCIES_FULFILLED,
  FETCH_BUILD_DEPENDENCIES_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
