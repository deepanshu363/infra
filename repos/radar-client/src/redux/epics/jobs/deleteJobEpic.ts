import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { DELETE_JOB, DELETE_JOB_FULFILLED, DELETE_JOB_REJECTED } from '../../slices/jobs';
import {
  FULFILLED_PAYLOAD_FROM_REQUEST,
  PENDING_PAYLOAD_FROM_REQUEST,
  ajaxPostEpicFactory,
} from '../../helpers/ajaxEpicFactory';

export const DELETE_JOB_API: Api = {
  action: 'delete',
  controller: 'buildsystemjob',
  method: 'delete',
};

export const deleteJobEpic = ajaxPostEpicFactory(
  DELETE_JOB_API,
  DELETE_JOB,
  DELETE_JOB_FULFILLED,
  DELETE_JOB_REJECTED,
  CANCEL,
  PENDING_PAYLOAD_FROM_REQUEST,
  FULFILLED_PAYLOAD_FROM_REQUEST,
);
