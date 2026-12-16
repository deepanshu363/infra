import { ReactNode } from 'react';
import { RootState } from '../redux/store';
import { PayloadActionCreator } from '@reduxjs/toolkit';
import { WithChildrenProps } from './Utility/WithChildrenProps';

export type Path = {
  value: string;
  hide?: boolean;
  optional?: boolean;
};

export type RouteDefinition =
  | ContainerRouteDefinition
  | LeafRouteDefinition
  | BranchRouteDefinition
  | IndexRouteDefinition;

export type ContainerRouteDefinition = {
  path?: Path[];
  element?: undefined;
  children: RouteDefinition[];
};

export type BranchRouteDefinition = {
  path?: Path[];
  element: (props: WithChildrenProps) => ReactNode;
  children: RouteDefinition[];
};

export type LeafRouteDefinition = {
  path: Path[];
  element: () => ReactNode;
  children?: undefined;
};

export type IndexRouteDefinition = {
  path?: undefined;
  element: () => ReactNode;
  children?: undefined;
};

export type ReduxPair<T> = {
  action: PayloadActionCreator<T>;
  selector: (state: RootState) => T;
};
