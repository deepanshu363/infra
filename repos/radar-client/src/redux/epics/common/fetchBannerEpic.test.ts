import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { FETCH_BANNER, FETCH_BANNER_FULFILLED, FETCH_BANNER_REJECTED } from '../../slices/common';
import { fetchBannerEpic } from './fetchBannerEpic';

ajaxGetEpicTester(
  { fetchBannerEpic },
  'BuildConfiguration/GetValuesForGroup?group=RADAR_BANNER',
  FETCH_BANNER,
  FETCH_BANNER_FULFILLED,
  FETCH_BANNER_REJECTED,
);
