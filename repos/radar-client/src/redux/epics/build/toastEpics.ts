import { AnyEpic } from '../../helpers/types';
import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import { createErrorToastPayload, createSuccessToastPayload } from '../../helpers/toast';
import {
  RESCHEDULE_AV_SCAN,
  RESCHEDULE_AV_SCAN_FULFILLED,
  RESCHEDULE_AV_SCAN_REJECTED,
  RETAIN,
  UPDATE_MILESTONE,
  UPDATE_MILESTONE_FULFILLED,
  UPDATE_MILESTONE_REJECTED,
} from '../../slices/build';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

export const toastEpics: AnyEpic[] = [
  mapActionsWithoutPayloads(RETAIN, CLOSE_ALL_TOASTS),
  mapActionsWithoutPayloads(UPDATE_MILESTONE, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(
    UPDATE_MILESTONE_FULFILLED,
    TOAST_SUCCESS,
    createSuccessToastPayload('build', 'updated'),
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_MILESTONE_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('build', 'updating'),
  ),
  mapActionsWithoutPayloads(RESCHEDULE_AV_SCAN, CLOSE_ALL_TOASTS),
  mapActionsWithDifferentPayloads(RESCHEDULE_AV_SCAN_FULFILLED, TOAST_SUCCESS, () => ({
    title: 'The av scan has been re-scheduled for the selected build.',
  })),
  mapActionsWithDifferentPayloads(
    RESCHEDULE_AV_SCAN_REJECTED,
    TOAST_ERROR,
    createErrorToastPayload('build', 're-scheduling the av scan for'),
  ),
];
