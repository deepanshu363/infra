import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_DOCKER_IMAGES,
  FETCH_DOCKER_IMAGES_FULFILLED,
  FETCH_DOCKER_IMAGES_REJECTED,
} from '../../slices/docker';
import { fetchImagesEpic } from './fetchImagesEpic';

ajaxGetEpicTester(
  { fetchImagesEpic },
  [{ payload: 'DUMMY', url: 'dockerImage/images?productName=DUMMY' }],
  FETCH_DOCKER_IMAGES,
  FETCH_DOCKER_IMAGES_FULFILLED,
  FETCH_DOCKER_IMAGES_REJECTED,
);
