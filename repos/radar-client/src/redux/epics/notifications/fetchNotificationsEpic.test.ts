import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_NOTIFICATIONS,
  FETCH_NOTIFICATIONS_FULFILLED,
  FETCH_NOTIFICATIONS_REJECTED,
} from '../../slices/notifications';
import { fetchNotificationsEpic } from './fetchNotificationsEpic';

ajaxGetEpicTester(
  { fetchNotificationsEpic },
  [
    {
      payload: 123,
      url: 'notification/subscriptions?productId=123',
    },
  ],
  FETCH_NOTIFICATIONS,
  FETCH_NOTIFICATIONS_FULFILLED,
  FETCH_NOTIFICATIONS_REJECTED,
);
