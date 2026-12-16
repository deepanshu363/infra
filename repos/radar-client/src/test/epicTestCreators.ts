import { ActionCreatorWithoutPayload, ActionCreatorWithPayload } from '@reduxjs/toolkit';
import {
  createErrorToastPayload as createErrorToastPayload,
  createSuccessToastPayload as createSuccessToastPayload,
} from '../redux/helpers/toast';
import { EpicTest } from './epicTester';
import { CLOSE_ALL_TOASTS, TOAST_ERROR, TOAST_SUCCESS } from '../redux/slices/toast';

export type ActionWithPayloadParameter = { [key: string]: ActionCreatorWithPayload<any> };
export type ActionWithoutPayloadParameter = { [key: string]: ActionCreatorWithoutPayload<any> };

export const createSimpleMapTest = (
  from: ActionWithPayloadParameter | ActionWithoutPayloadParameter,
  to: ActionWithoutPayloadParameter,
): EpicTest => {
  const nameFrom = Object.keys(from)[0];
  const nameTo = Object.keys(to)[0];
  return {
    name: `map from ${nameFrom} to ${nameTo}`,
    hot: ['a', { a: from[nameFrom]({} as any) }],
    output: ['a', { a: to[nameTo]() }],
  };
};

export const createMapWithStateTest = (
  from: ActionWithPayloadParameter | ActionWithoutPayloadParameter,
  to: ActionWithPayloadParameter,
  payload: any,
  state: any,
): EpicTest => {
  const nameFrom = Object.keys(from)[0];
  const nameTo = Object.keys(to)[0];
  return {
    name: `map from ${nameFrom} to ${nameTo}`,
    hot: ['a', { a: from[nameFrom]({} as any) }],
    output: ['a', { a: to[nameTo](payload) }],
    state,
  };
};

export const createCloseAllToastsTest = (from: ActionWithPayloadParameter): EpicTest => {
  const name = Object.keys(from)[0];
  return {
    name: `${name} to CLOSE_ALL_TOASTS`,
    hot: ['a', { a: from[name]({} as any) }],
    output: ['a', { a: CLOSE_ALL_TOASTS() }],
  };
};

export const createSuccessToastTest = (
  from: ActionWithPayloadParameter,
  item: string,
  action?: string,
  plural: boolean = false,
): EpicTest => {
  const name = Object.keys(from)[0];
  return {
    name: `${name} to TOAST_SUCCESS`,
    hot: ['a', { a: from[name]({} as any) }],
    output: ['a', { a: TOAST_SUCCESS(createSuccessToastPayload(item, action, plural)()) }],
  };
};

export const createErrorToastTest = (
  from: ActionWithPayloadParameter,
  item: string,
  action?: string,
): EpicTest => {
  const name = Object.keys(from)[0];
  return {
    name: `${name} to TOAST_ERROR`,
    hot: ['a', { a: from[name]('OOPS!') }],
    output: ['a', { a: TOAST_ERROR(createErrorToastPayload(item, action)('OOPS!')) }],
  };
};
