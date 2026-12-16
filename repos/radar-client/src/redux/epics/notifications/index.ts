import { fetchNotificationsEpic } from './fetchNotificationsEpic';
import { toastEpics } from './toastEpics';
import { updateNotificationEpic } from './updateNotificationEpic';

export const notificationsEpics = [fetchNotificationsEpic, updateNotificationEpic, ...toastEpics];
