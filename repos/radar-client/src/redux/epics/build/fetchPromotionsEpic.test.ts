import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_PROMOTIONS_FULFILLED,
  FETCH_BUILD_PROMOTIONS_REJECTED,
} from '../../slices/build';
import { fetchPromotionsEpic } from './fetchPromotionsEpic';

ajaxGetEpicTester(
  { fetchPromotionsEpic },
  [
    {
      url: 'Build/BuildMilestoneHistory?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_PROMOTIONS_FULFILLED,
  FETCH_BUILD_PROMOTIONS_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);
