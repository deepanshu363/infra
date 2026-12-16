import { createSimpleMapTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { filterFavoritesEpics } from './filterFavoritesEpics';
import { TOGGLE_FAVORITE_FULFILLED } from '../../slices/product';
import { TOGGLE_FAVORITES, FILTER_NAVIGATION_DATA } from '../../slices/navigation';

let index = 0;
epicTester({ filterFavoritesEpics: filterFavoritesEpics[index++] }, [
  createSimpleMapTest({ TOGGLE_FAVORITES }, { FILTER_NAVIGATION_DATA }),
]);
epicTester({ filterFavoritesEpics: filterFavoritesEpics[index++] }, [
  createSimpleMapTest({ TOGGLE_FAVORITE_FULFILLED }, { FILTER_NAVIGATION_DATA }),
]);
