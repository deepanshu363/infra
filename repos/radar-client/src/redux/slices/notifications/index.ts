import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { Notification, NotificationsState } from './types';
import { SHOW_EDIT_NOTIFICATION_MODAL } from '../modals';
import { normalizeEmails } from './helpers';

const newNotification: Notification = {
  Id: 0,
  Name: '',
  Description: '',
  Email: '',
};

export const initialState: NotificationsState = {
  productId: 0,
  managing: false,
  notification: { ...newNotification },
  notifications: {
    data: [],
    error: '',
    fetching: false,
  },
};

export const slice = createSlice({
  name: 'notifications',
  initialState,
  reducers: {
    FETCH_NOTIFICATIONS: (state, action: PayloadAction<number>) => {
      state.notifications.fetching = true;
      state.notifications.error = '';
      if (action.payload !== state.productId) {
        state.notifications.data = [];
        state.productId = action.payload;
      }
    },
    FETCH_NOTIFICATIONS_FULFILLED: (state, action: PayloadAction<Notification[]>) => {
      state.notifications.fetching = false;
      state.notifications.data = action.payload;
    },
    FETCH_NOTIFICATIONS_REJECTED: (state, action: PayloadAction<string>) => {
      state.notifications.fetching = false;
      state.notifications.error = action.payload;
    },
    UPDATE_NOTIFICATION: state => {
      state.managing = true;
    },
    UPDATE_NOTIFICATION_FULFILLED: state => {
      state.managing = false;
      state.notifications.data = state.notifications.data.map(n => {
        if (state.notification?.Id == n.Id) {
          return {
            ...state.notification,
            Email: normalizeEmails(state.notification.Email),
          };
        }
        return n;
      });
      state.notification = { ...newNotification };
    },
    UPDATE_NOTIFICATION_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    SET_NOTIFICATION_EMAILS: (state, action: PayloadAction<string>) => {
      if (state.notification) {
        state.notification.Email = action.payload;
      }
    },
  },
  extraReducers: builder =>
    builder.addCase(SHOW_EDIT_NOTIFICATION_MODAL, (state, action) => {
      state.notification = action.payload;
    }),
});

export const {
  FETCH_NOTIFICATIONS,
  FETCH_NOTIFICATIONS_FULFILLED,
  FETCH_NOTIFICATIONS_REJECTED,
  UPDATE_NOTIFICATION,
  UPDATE_NOTIFICATION_FULFILLED,
  UPDATE_NOTIFICATION_REJECTED,
  SET_NOTIFICATION_EMAILS,
} = slice.actions;

export default slice.reducer;
