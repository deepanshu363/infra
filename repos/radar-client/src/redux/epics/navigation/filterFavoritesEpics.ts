import { FILTER_NAVIGATION_DATA, TOGGLE_FAVORITES } from '../../slices/navigation';
import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import { TOGGLE_FAVORITE_FULFILLED } from '../../slices/product';

export const filterFavoritesEpics = [
  // apply the filter when toggling between
  // displaying all products and just the favorites
  mapActionsWithoutPayloads(TOGGLE_FAVORITES, FILTER_NAVIGATION_DATA),
  // apply the filter when toggling
  // the favorite status of a product
  mapActionsWithoutPayloads(TOGGLE_FAVORITE_FULFILLED, FILTER_NAVIGATION_DATA),
];
