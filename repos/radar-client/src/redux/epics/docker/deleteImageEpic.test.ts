import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DELETE_DOCKER_IMAGE,
  DELETE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_REJECTED,
} from '../../slices/docker';
import { deleteImageEpic, DELETE_DOCKER_IMAGE_API } from './deleteImageEpic';

ajaxPostEpicTester(
  { deleteImageEpic },
  DELETE_DOCKER_IMAGE_API,
  DELETE_DOCKER_IMAGE,
  DELETE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_REJECTED,
);
