import { ReactNode } from 'react';

type WithOptgroupProps = {
  label?: string;
  children: ReactNode;
};

/**
 * Wrapper used in `SelectControl` to add `optgroup`s,
 * but only if a label is specified for the group
 *
 * @param props The component props
 */
export const WithOptgroup = ({ label, children }: WithOptgroupProps) => {
  if (label) {
    return <optgroup label={label}>{children}</optgroup>;
  } else {
    return <>{children}</>;
  }
};
