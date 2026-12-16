import { describe, expect, it } from 'vitest';
import { createGroup, createValue } from './helpers';

describe('configuration helpers', () => {
  it('should create value without NewKey', () => {
    expect(
      createValue({
        Key: 'Key',
        Value: 'Value',
        Description: 'Description',
        Groups: [],
      }),
    ).toEqual({
      Key: '',
      Value: 'Value',
      Description: 'Description',
      Groups: [],
    });
  });
  it('should create value with NewKey', () => {
    expect(
      createValue({
        Key: 'Key',
        NewKey: 'NewKey',
        Value: 'Value',
        Description: 'Description',
        Groups: [],
      }),
    ).toEqual({
      Key: 'NewKey',
      NewKey: 'NewKey',
      Value: 'Value',
      Description: 'Description',
      Groups: [],
    });
  });
  it('should create group without NewName', () => {
    expect(
      createGroup({
        Name: 'Name',
        Description: 'Description',
      }),
    ).toEqual({
      Name: '',
      Description: 'Description',
    });
  });
  it('should create group with NewName', () => {
    expect(
      createGroup({
        Name: 'Name',
        NewName: 'NewName',
        Description: 'Description',
      }),
    ).toEqual({
      Name: 'NewName',
      NewName: 'NewName',
      Description: 'Description',
    });
  });
});
