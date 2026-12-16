import { Fetch } from '../../helpers/types';

export type Notification = {
  Id: number;
  Name: string;
  Description: string;
  Email: string | null;
};

export type NotificationsState = {
  productId: number;
  managing: boolean;
  notification: Notification;
  notifications: Fetch<Notification[]>;
};
