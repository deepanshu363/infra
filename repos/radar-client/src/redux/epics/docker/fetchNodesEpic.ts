import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_DOCKER_NODES,
  FETCH_DOCKER_NODES_FULFILLED,
  FETCH_DOCKER_NODES_REJECTED,
} from '../../slices/docker';

export const fetchNodesEpic = ajaxGetEpicFactory(
  'dockerImage/nodes',
  FETCH_DOCKER_NODES,
  FETCH_DOCKER_NODES_FULFILLED,
  FETCH_DOCKER_NODES_REJECTED,
);
