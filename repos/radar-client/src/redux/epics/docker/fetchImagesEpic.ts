import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_DOCKER_IMAGES,
  FETCH_DOCKER_IMAGES_FULFILLED,
  FETCH_DOCKER_IMAGES_REJECTED,
} from '../../slices/docker';

export const fetchImagesEpic = ajaxGetEpicFactory(
  (payload: string) => `dockerImage/images?productName=${payload}`,
  FETCH_DOCKER_IMAGES,
  FETCH_DOCKER_IMAGES_FULFILLED,
  FETCH_DOCKER_IMAGES_REJECTED,
);
