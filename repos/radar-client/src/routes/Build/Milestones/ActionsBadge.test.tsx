import { Action } from '../../../redux/slices/build/types';
import { ActionsBadge } from './ActionsBadge';
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';

describe('<ActionsBadge />', () => {
  afterEach(() => {
    cleanup();
  });
  const action: Action = {
    Build: null as any,
    Message: 'some message',
    Name: 'some action',
    Timestamp: 'today',
    Type: 'Info',
  };

  it('should render default', () => {
    render(<ActionsBadge actions={[]} />);
    expect(screen.getByText('0')).toBeInTheDocument();
  });
  it('should render success', () => {
    render(<ActionsBadge actions={[action]} />);
    expect(screen.getByText('1')).toBeInTheDocument();
  });
  it('should render warning', () => {
    const actions: Action[] = [action, { ...action, Type: 'Warning' }];
    render(<ActionsBadge actions={actions} />);
    expect(screen.getByText('2')).toBeInTheDocument();
  });
  it('should render error', () => {
    const actions: Action[] = [
      action,
      { ...action, Type: 'Warning' },
      { ...action, Type: 'Error' },
    ];
    render(<ActionsBadge actions={actions} />);
    expect(screen.getByText('3')).toBeInTheDocument();
  });
});
