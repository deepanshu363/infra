import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
} from '../../slices/product';
import { TOGGLE_FAVORITE_API, favoriteProductEpic } from './favoriteProductEpic';

ajaxPostEpicTester(
  { favoriteProductEpic },
  TOGGLE_FAVORITE_API,
  TOGGLE_FAVORITE,
  TOGGLE_FAVORITE_FULFILLED,
  TOGGLE_FAVORITE_REJECTED,
);
