import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  EMPTY_PRODUCT_NAME,
} from '../../slices/docker';
import { createImageEpic, CREATE_DOCKER_IMAGE_API } from './createImageEpic';

ajaxPostEpicTester(
  { createImageEpic },
  CREATE_DOCKER_IMAGE_API,
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  CANCEL,
  [
    {
      state: {
        docker: {
          image: {
            Id: 123,
            ProductName: 'DUMMY',
          },
        },
      },
      mapped: {
        Id: 123,
        ProductName: 'DUMMY',
      },
    },
    {
      state: {
        docker: {
          image: {
            Id: 123,
            ProductName: EMPTY_PRODUCT_NAME,
          },
        },
      },
      mapped: {
        Id: 123,
        ProductName: null,
      },
    },
  ],
);
