import { closeToastEpic } from './closeToastEpic';
import { mapToastEpics } from './mapToastEpics';

export const toastEpics = [...mapToastEpics, closeToastEpic];
