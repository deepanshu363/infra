import { CSSProperties, ReactNode } from 'react';

/**
 * Generic reusable types for use with
 * components that wrap other components.
 */
export type WithChildrenProps = {
  children: ReactNode;
};
export type WithOptionalChildrenProps = {
  children?: ReactNode;
};
export type WithChildrenAndStyleProps = {
  children: ReactNode;
  style?: CSSProperties;
};
