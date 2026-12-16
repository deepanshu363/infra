import { Fragment, ReactNode } from 'react';

type JoinProps = {
  children: ReactNode[];
  glue: ReactNode;
  last?: ReactNode;
};

/**
 * Joins an array of elements on another element.
 *
 * @param props The component props
 * @param props.children The children elements to join
 * @param props.glue The element to place between the elements in `children`
 * @param props.last The optional element to place between the last two `children`
 */
export const Join = ({ children, glue, last }: JoinProps) => {
  if (!last) {
    last = glue;
  }
  return (
    <>
      {children.reduce((prev, next, index, arr) => {
        if (prev === null) {
          return [next];
        } else if (index === arr.length - 1) {
          return [prev, <Fragment key={index}>{last}</Fragment>, next];
        } else {
          return [prev, <Fragment key={index}>{glue}</Fragment>, next];
        }
      }, null)}
    </>
  );
};
