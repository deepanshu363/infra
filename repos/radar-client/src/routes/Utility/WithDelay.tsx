import { Dispatch, ReactNode, SetStateAction, useEffect, useState } from 'react';
import { WithChildrenProps } from './WithChildrenProps';

type SkipFrameProps = {
  children: ReactNode;
  value: boolean;
  setValue: Dispatch<SetStateAction<boolean>>;
};

/**
 * Update the state in its parent, skips a render,
 * then re-renders its children.
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 * @param props.value The guard value
 * @param props.setValue The method that turns off the guard after the first render
 */
export const SkipFrame = ({ children, value, setValue }: SkipFrameProps) => {
  useEffect(() => {
    setValue(true);
  }, [setValue]);
  if (!value) {
    return null;
  }
  return <>{children}</>;
};

/**
 * Skips a render to allow the parent component to dispatch a redux action
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const WithDelay = ({ children }: WithChildrenProps) => {
  const [value, setValue] = useState<boolean>(false);
  return (
    <SkipFrame value={value} setValue={setValue}>
      {children}
    </SkipFrame>
  );
};
