import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_PROMOTIONS_FULFILLED,
  FETCH_BUILD_PROMOTIONS_REJECTED,
} from '../../slices/build';

export const fetchPromotionsEpic = ajaxGetEpicFactory(
  (payload: number) => `Build/BuildMilestoneHistory?BuildRecordId=${payload}`,
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_PROMOTIONS_FULFILLED,
  FETCH_BUILD_PROMOTIONS_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
