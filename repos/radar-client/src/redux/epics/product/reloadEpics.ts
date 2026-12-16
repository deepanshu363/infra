import { NAVIGATE } from '../../actions/url';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { FETCH_NAVIGATION } from '../../slices/navigation';
import { DISABLE_PRODUCT_FULFILLED } from '../../slices/product';

export const reloadEpics = [
  mapActionsWithoutPayloads(DISABLE_PRODUCT_FULFILLED, FETCH_NAVIGATION),
  mapActionsWithDifferentPayloads(DISABLE_PRODUCT_FULFILLED, NAVIGATE, () => '/'),
];
