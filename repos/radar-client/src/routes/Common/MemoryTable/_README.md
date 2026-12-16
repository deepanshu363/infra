The `MemoryTable` component is designed to be used for displaying
tables from data that is entirely stored in memory. If you need
to display data that is only partially loaded into memory, with
the remainder being available in the backend server, then you should
consider a custom solution possibly something more similar
to the `BuildsTable` component.

In order to display a table, it is necessary to provide
the specification for the columns to be displayed. Each column
can, by default, only reference an immediate field in the object.
This is done using the builder object that is injected as an
argument into the `columns` property.

For example, if you want to display a list of `User`s:

```jsx
  <MemoryTable<User>
    columns={builder =>
      builder
        .INTEGER({ field: 'id' })
        .STRING({ field: 'name' })
        .NULLABLE_STRING({ field: 'email' })
        .RELATIVE_DATE({ field: 'lastLogin' })
    }
    fetch={FETCH_ALL_USERS()}
    help={true}
    id="users"
    selectors={{
      data: state => state.permissions.users,
      error: state => state.permissions.error,
      fetching: state => state.permissions.fetchingUsers,
    }}
  />
```

For more examples check the pages in the [Admin](../../Admin/) folder.

When working on the underlying implementation of this generic table component,
please note that:

1. The data must be stored must be stored in redux and must be pointed to by the selectors. See also [`useTableData` hook](./hooks/useTableData.ts).
1. The state for each displayed table is stored in the [`tables` redux slice](../../../redux/slices/tables/). This includes filtering, sorting and pagination. See also [`useTableState` hook](./hooks/useTableState.ts).
1. Any static configuration for the table, such as its id, selectors and columns specifications are stored in a custom React context. See also [`useTableContext` hook](./hooks/useTableContext.ts).
