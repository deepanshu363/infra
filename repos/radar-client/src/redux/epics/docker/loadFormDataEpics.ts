import { FETCH_DOCKER_NODES } from '../../slices/docker';
import { FETCH_PRODUCTS } from '../../slices/launchpad';
import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import { SHOW_EDIT_DOCKER_IMAGE_MODAL } from '../../slices/modals';

export const loadProductsEpic = mapActionsWithoutPayloads(
  SHOW_EDIT_DOCKER_IMAGE_MODAL,
  FETCH_PRODUCTS,
  (_, state) => state.launchpad.products.length === 0,
);

export const loadNodesEpic = mapActionsWithoutPayloads(
  SHOW_EDIT_DOCKER_IMAGE_MODAL,
  FETCH_DOCKER_NODES,
  (_, state) => state.docker.nodes.length === 0,
);
