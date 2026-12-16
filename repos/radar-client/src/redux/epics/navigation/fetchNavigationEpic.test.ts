import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_NAVIGATION,
  FETCH_NAVIGATION_FULFILLED,
  FETCH_NAVIGATION_REJECTED,
} from '../../slices/navigation';
import { fetchNavigationEpic } from './fetchNavigationEpic';

ajaxGetEpicTester(
  { fetchNavigationEpic },
  'Navigation/Navigation',
  FETCH_NAVIGATION,
  FETCH_NAVIGATION_FULFILLED,
  FETCH_NAVIGATION_REJECTED,
);
