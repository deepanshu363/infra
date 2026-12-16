import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
} from '../../slices/docker';
import { updateImageEpic, UPDATE_DOCKER_IMAGE_API } from './updateImageEpic';

ajaxPostEpicTester(
  { updateImageEpic },
  UPDATE_DOCKER_IMAGE_API,
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
  CANCEL,
  [{ state: { docker: { image: 'DUMMY' } }, mapped: 'DUMMY' }],
);
