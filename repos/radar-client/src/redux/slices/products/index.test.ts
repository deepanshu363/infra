import { describe, expect, it } from 'vitest';
import {
  initialState,
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_REJECTED,
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_REJECTED,
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_REJECTED,
} from '.';
import reducer from '.';

describe('Redux user reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle UPDATE_CAN_KEEP_PENDING', () => {
    expect(
      reducer(
        initialState,
        UPDATE_CAN_KEEP_PENDING({ ProductID: 123, CanKeepNodeOnFailure: true }),
      ),
    ).toEqual({ ...initialState, managingCanKeep: 123 });
  });
  it('should handle UPDATE_CAN_KEEP_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managingCanKeep: 123 },
        UPDATE_CAN_KEEP_FULFILLED({ ProductID: 123, CanKeepNodeOnFailure: true }),
      ),
    ).toEqual(initialState);
  });
  it('should handle UPDATE_CAN_KEEP_REJECTED', () => {
    expect(
      reducer({ ...initialState, managingCanKeep: 123 }, UPDATE_CAN_KEEP_REJECTED('oops')),
    ).toEqual(initialState);
  });

  it('should handle UPDATE_VM_SIZE_PENDING', () => {
    expect(
      reducer(initialState, UPDATE_VM_SIZE_PENDING({ ProductID: 123, MaxVMSize: 'medium' })),
    ).toEqual({ ...initialState, managingVmSize: 123 });
  });
  it('should handle UPDATE_VM_SIZE_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managingVmSize: 123 },
        UPDATE_VM_SIZE_FULFILLED({ ProductID: 123, MaxVMSize: 'medium' }),
      ),
    ).toEqual(initialState);
  });
  it('should handle UPDATE_VM_SIZE_REJECTED', () => {
    expect(
      reducer({ ...initialState, managingVmSize: 123 }, UPDATE_VM_SIZE_REJECTED('oops')),
    ).toEqual(initialState);
  });

  it('should handle UPDATE_ACTIVE_FLAG_PENDING', () => {
    expect(
      reducer(initialState, UPDATE_ACTIVE_FLAG_PENDING({ ProductID: 123, Active: true })),
    ).toEqual({ ...initialState, managingActiveFlag: 123 });
  });
  it('should handle UPDATE_ACTIVE_FLAG_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managingActiveFlag: 123 },
        UPDATE_ACTIVE_FLAG_FULFILLED({ ProductID: 123, Active: true }),
      ),
    ).toEqual(initialState);
  });
  it('should handle UPDATE_ACTIVE_FLAG_REJECTED', () => {
    expect(
      reducer({ ...initialState, managingActiveFlag: 123 }, UPDATE_ACTIVE_FLAG_REJECTED('oops')),
    ).toEqual(initialState);
  });
});
