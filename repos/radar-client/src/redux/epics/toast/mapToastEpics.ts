import { id } from '../../../utilities/id';
import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';
import { TOAST, TOAST_ERROR, TOAST_INFO, TOAST_SUCCESS } from '../../slices/toast';

export const mapToastEpics = [
  mapActionsWithDifferentPayloads(TOAST_INFO, TOAST, payload => ({
    ...payload,
    id: id(),
    duration: 5000,
    style: 'info' as const,
  })),
  mapActionsWithDifferentPayloads(TOAST_SUCCESS, TOAST, payload => ({
    ...payload,
    id: id(),
    duration: 5000,
    style: 'success' as const,
  })),
  mapActionsWithDifferentPayloads(TOAST_ERROR, TOAST, payload => ({
    ...payload,
    id: id(),
    duration: null,
    style: 'danger' as const,
  })),
];
