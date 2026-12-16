import { ReactNode } from 'react';

type WizardProps = {
  children: ReactNode;
};

/**
 * A wrapper for Wizard steps
 *
 * @param props The component props
 * @param props.children The wizard steps to wrap
 */
export const Wizard = ({ children }: WizardProps) => {
  return <div style={{ display: 'grid', overflow: 'auto' }}>{children}</div>;
};
