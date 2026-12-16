import { PayloadActionCreator } from '@reduxjs/toolkit';
import { ReactNode } from 'react';
import { useDispatch } from 'react-redux';

type StepProps = {
  n: number;
  action: PayloadActionCreator<number>;
  children: ReactNode;
  padding?: number;
};

const percent = (n: number) => n * 10 + '%';

/**
 * Displays a single wizard step
 *
 * @param props The component props
 * @param props.n The step number
 * @param props.action The action to dispatch when clicking the back button
 * @param props.children The components to display inside the step
 * @param props.padding The amount of padding to place around the content
 */
export const Step = ({ n, action, children, padding = 20 }: StepProps) => {
  const dispatch = useDispatch();
  return (
    <>
      <button
        onClick={() => dispatch(action(n - 1))}
        className="border-right border-light bg-body bg-opacity-50"
        style={{
          borderTop: 'none',
          borderBottom: 'none',
          borderLeft: 'none',
          cursor: 'pointer',
          display: n === 0 ? 'none' : undefined,
          gridColumn: 1,
          gridRow: 1,
          left: percent(n - 1),
          overflow: 'auto',
          textAlign: 'center',
          top: 0,
          width: '10%',
        }}
      >
        <div className="text-gray" style={{ position: 'sticky', top: '50%' }}>
          ◀
        </div>
      </button>
      <div
        className="bg-body"
        style={{
          gridColumn: 1,
          gridRow: 1,
          overflow: 'auto',
          top: 0,
          left: percent(n),
          width: percent(10 - n),
        }}
      >
        <div style={{ padding }}>{children}</div>
      </div>
    </>
  );
};
