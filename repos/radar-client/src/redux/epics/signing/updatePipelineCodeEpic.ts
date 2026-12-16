import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import {
  ADD_SIGNING_PIPELINE_PATH,
  SET_SIGNING_PIPELINE_PATH,
  SHOW_SIGNING_PIPELINE_MODAL,
  UPDATE_SIGNING_PIPELINE_CODE,
} from '../../slices/signing';

export const updatePipelineEpics = [
  mapActionsWithoutPayloads(ADD_SIGNING_PIPELINE_PATH, UPDATE_SIGNING_PIPELINE_CODE),
  mapActionsWithoutPayloads(SHOW_SIGNING_PIPELINE_MODAL, UPDATE_SIGNING_PIPELINE_CODE),
  mapActionsWithoutPayloads(SET_SIGNING_PIPELINE_PATH, UPDATE_SIGNING_PIPELINE_CODE),
];
