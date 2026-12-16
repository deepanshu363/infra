import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import {
  CREATE_COMPONENT_FULFILLED,
  CREATE_PRODUCT_FULFILLED,
  FETCH_PRODUCTS,
  UPDATE_VERSION_FULFILLED,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_PRODUCT_FULFILLED,
} from '../../slices/launchpad';
import { FETCH_NAVIGATION } from '../../slices/navigation';

export const reloadEpics = [
  mapActionsWithoutPayloads(CREATE_PRODUCT_FULFILLED, FETCH_PRODUCTS),
  mapActionsWithoutPayloads(CREATE_PRODUCT_FULFILLED, FETCH_NAVIGATION),
  mapActionsWithoutPayloads(CREATE_COMPONENT_FULFILLED, FETCH_PRODUCTS),
  mapActionsWithoutPayloads(CREATE_COMPONENT_FULFILLED, FETCH_NAVIGATION),
  mapActionsWithoutPayloads(UPDATE_PRODUCT_FULFILLED, FETCH_PRODUCTS),
  mapActionsWithoutPayloads(UPDATE_PRODUCT_FULFILLED, FETCH_NAVIGATION),
  mapActionsWithoutPayloads(UPDATE_COMPONENT_FULFILLED, FETCH_PRODUCTS),
  mapActionsWithoutPayloads(UPDATE_COMPONENT_FULFILLED, FETCH_NAVIGATION),
  mapActionsWithoutPayloads(UPDATE_VERSION_FULFILLED, FETCH_PRODUCTS),
  mapActionsWithoutPayloads(UPDATE_VERSION_FULFILLED, FETCH_NAVIGATION),
];
