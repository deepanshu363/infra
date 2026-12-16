import { TestScheduler } from 'rxjs/testing';
import { expect } from 'vitest';

export const testScheduler = () =>
  new TestScheduler((actual, expected) => {
    expect(actual).toEqual(expected);
  });
