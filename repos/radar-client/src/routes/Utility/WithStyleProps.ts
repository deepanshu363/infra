import { CSSProperties } from 'react';

/**
 * Generic reusable type for use with components
 * that have an optional style over-ride.
 */
export type WithStyleProps = {
  style?: CSSProperties;
};
