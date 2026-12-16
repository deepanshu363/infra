import { BuildRouteParams } from '../../../hooks/useRouteParams';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import { FETCH_BUILD, FETCH_BUILD_FULFILLED, FETCH_BUILD_REJECTED } from '../../slices/build';

export const fetchBuildEpic = ajaxGetEpicFactory(
  (payload: BuildRouteParams) =>
    `Build/HighLevelBuildReport?productName=${payload.product}&componentName=${payload.component}&componentVersion=${payload.version}&branch=${payload.branch}&buildNumber=${payload.build}`,
  FETCH_BUILD,
  FETCH_BUILD_FULFILLED,
  FETCH_BUILD_REJECTED,
);
