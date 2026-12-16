import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { toastEpics } from './toastEpics';
import {
  CREATE_DOCKER_IMAGE,
  CREATE_DOCKER_IMAGE_FULFILLED,
  CREATE_DOCKER_IMAGE_REJECTED,
  DELETE_DOCKER_IMAGE,
  DELETE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_REJECTED,
  UPDATE_DOCKER_IMAGE,
  UPDATE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_REJECTED,
} from '../../slices/docker';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ CREATE_DOCKER_IMAGE }),
  createSuccessToastTest({ CREATE_DOCKER_IMAGE_FULFILLED }, 'docker image', 'created'),
  createErrorToastTest({ CREATE_DOCKER_IMAGE_REJECTED }, 'docker image', 'creating'),
  createCloseAllToastsTest({ UPDATE_DOCKER_IMAGE }),
  createSuccessToastTest({ UPDATE_DOCKER_IMAGE_FULFILLED }, 'docker image', 'updated'),
  createErrorToastTest({ UPDATE_DOCKER_IMAGE_REJECTED }, 'docker image', 'updating'),
  createCloseAllToastsTest({ DELETE_DOCKER_IMAGE }),
  createSuccessToastTest({ DELETE_DOCKER_IMAGE_FULFILLED }, 'docker image', 'deleted'),
  createErrorToastTest({ DELETE_DOCKER_IMAGE_REJECTED }, 'docker image', 'deleting'),
]);
