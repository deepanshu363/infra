import {
  FETCH_NAVIGATION,
  FETCH_NAVIGATION_FULFILLED,
  FETCH_NAVIGATION_REJECTED,
} from '../../slices/navigation';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';

export const fetchNavigationEpic = ajaxGetEpicFactory(
  'Navigation/Navigation',
  FETCH_NAVIGATION,
  FETCH_NAVIGATION_FULFILLED,
  FETCH_NAVIGATION_REJECTED,
);
