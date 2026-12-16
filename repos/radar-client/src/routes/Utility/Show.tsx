import { ReactNode } from 'react';
import { RootState } from '../../redux/store';
import { useSelector } from 'react-redux';

type ShowProps = {
  value: boolean | ((state: RootState) => boolean);
  children: ReactNode;
};

/**
 * Shows or hides the wrapped children components depending on a boolean value
 * Opposite of `ShowUnless`.
 *
 * @param props The component props
 * @param props.value Either a `boolean` or a redux selector that returns a `boolean`
 * @param props.children The components to show or hide
 */
export const ShowIf = ({ value, children }: ShowProps) => {
  value = useSelector(typeof value === 'boolean' ? () => value : value);
  if (value) {
    return <>{children}</>;
  } else {
    return null;
  }
};

/**
 * Shows or hides the wrapped children components depending on a boolean value.
 * Opposite of `ShowIf`.
 *
 * @param props The component props
 * @param props.value Either a `boolean` or a redux selector that returns a `boolean`
 * @param props.children The components to show or hide
 */
export const ShowUnless = ({ value, children }: ShowProps) => {
  value = useSelector(typeof value === 'boolean' ? () => value : value);
  if (!value) {
    return <>{children}</>;
  }
  return null;
};
