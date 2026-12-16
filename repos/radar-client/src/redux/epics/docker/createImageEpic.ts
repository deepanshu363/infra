import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  EMPTY_PRODUCT_NAME,
} from '../../slices/docker';

export const CREATE_DOCKER_IMAGE_API: Api = {
  action: 'create',
  controller: 'dockerimage',
  method: 'create',
};

export const createImageEpic = ajaxPostEpicFactory(
  CREATE_DOCKER_IMAGE_API,
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  CANCEL,
  (_, state) => {
    const productName = state.docker.image.ProductName;
    return {
      ...state.docker.image,
      ProductName: productName === EMPTY_PRODUCT_NAME ? null : productName,
    };
  },
);
