import { FETCH_BANNER, FETCH_BANNER_FULFILLED, FETCH_BANNER_REJECTED } from '../../slices/common';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';

export const fetchBannerEpic = ajaxGetEpicFactory(
  'BuildConfiguration/GetValuesForGroup?group=RADAR_BANNER',
  FETCH_BANNER,
  FETCH_BANNER_FULFILLED,
  FETCH_BANNER_REJECTED,
);
