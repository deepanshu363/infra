import { ReactNode } from 'react';

export type IconWithTextProps = {
  title: string;
  children: ReactNode;
};

/**
 * Vertically centered icon with text to the right.
 */
export const IconWithText = ({ title, children }: IconWithTextProps) => (
  <div style={{ alignItems: 'center', display: 'flex' }}>
    <div style={{ display: 'flex', width: 32 }}>{children}</div>
    <div
      style={{
        fontSize: 12,
        fontWeight: 'normal',
        marginTop: 1,
        marginRight: 10,
        whiteSpace: 'nowrap',
      }}
    >
      {title}
    </div>
  </div>
);
