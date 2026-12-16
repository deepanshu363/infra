import { ReactNode } from 'react';

export type ToastMessage = {
  title: string;
  subtitle?: ReactNode;
};

export type Toast = ToastMessage & {
  style: 'info' | 'success' | 'danger';
  duration: number | null;
  id: number;
};

export type ToastState = {
  data: Toast[];
};
