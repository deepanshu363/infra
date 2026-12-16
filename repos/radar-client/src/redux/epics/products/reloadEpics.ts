import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import { FETCH_NAVIGATION } from '../../slices/navigation';
import { UPDATE_ACTIVE_FLAG_FULFILLED } from '../../slices/products';

export const reloadEpics = [
  mapActionsWithoutPayloads(UPDATE_ACTIVE_FLAG_FULFILLED, FETCH_NAVIGATION),
];
