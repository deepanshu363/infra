import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_PARAMETERS,
  FETCH_BUILD_PARAMETERS_FULFILLED,
  FETCH_BUILD_PARAMETERS_REJECTED,
} from '../../slices/build';

export const fetchParametersEpic = ajaxGetEpicFactory(
  (payload: number) => `Build/GetParameters?BuildRecordId=${payload}`,
  FETCH_BUILD_PARAMETERS,
  FETCH_BUILD_PARAMETERS_FULFILLED,
  FETCH_BUILD_PARAMETERS_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
