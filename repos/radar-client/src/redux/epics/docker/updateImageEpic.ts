import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
} from '../../slices/docker';

export const UPDATE_DOCKER_IMAGE_API: Api = {
  action: 'update',
  controller: 'dockerimage',
  method: 'update',
};

export const updateImageEpic = ajaxPostEpicFactory(
  UPDATE_DOCKER_IMAGE_API,
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
  CANCEL,
  (_, state) => state.docker.image,
);
