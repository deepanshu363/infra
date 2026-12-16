import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_DOCKER_NODES,
  FETCH_DOCKER_NODES_FULFILLED,
  FETCH_DOCKER_NODES_REJECTED,
} from '../../slices/docker';
import { fetchNodesEpic } from './fetchNodesEpic';

ajaxGetEpicTester(
  { fetchNodesEpic },
  'dockerImage/nodes',
  FETCH_DOCKER_NODES,
  FETCH_DOCKER_NODES_FULFILLED,
  FETCH_DOCKER_NODES_REJECTED,
);
