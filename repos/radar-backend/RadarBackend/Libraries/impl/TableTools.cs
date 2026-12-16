using RadarBackend.Extensions.Filter;
using RadarBackend.Extensions.Sort;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Libraries.impl
{
    /// <summary>
    /// Base class for server-side filtering, sorting and pagination for tables.
    /// </summary>
    /// <typeparam name="TSource">The database entity to be handled</typeparam>
    /// <typeparam name="TSink">The formatted entity that is returned to the client</typeparam>
    /// <seealso cref="Extensions.Filter"/>
    /// <seealso cref="Extensions.Sort"/>
    public abstract class TableTools<TSource, TSink> : ITableTools<TSource, TSink>
    {
        /// <summary>
        /// One-shot process the client request
        /// </summary>
        /// <param name="query">The database collection to process</param>
        /// <param name="request">The client request</param>
        /// <returns>A collection of processed entities</returns>
        public IEnumerable<TSink> Process(IQueryable<TSource> query, TableDisplayRequest request)
        {
            var filtered = Filter(query, request.Filters);
            var sorted = Sort(filtered, request.SortColumn, request.SortAscending);
            var paginated = Paginate(sorted, request.Skip, request.Take);
            var formatted = Format(paginated);
            return formatted;
        }

        /// <summary>
        /// Apply user filters to the database collection (search)
        /// </summary>
        /// <param name="query">The database collection to process</param>
        /// <param name="filters">The filters to apply</param>
        /// <returns>The filtered collection</returns>
        public IQueryable<TSource> Filter(IQueryable<TSource> query, IEnumerable<Filter> filters)
        {
            return query.Filter(filters);
        }

        /// <summary>
        /// Sort the database collection
        /// </summary>
        /// <param name="query">The database collection to process</param>
        /// <param name="sortColumn">The name of the database column to sort by</param>
        /// <param name="sortAscending">True to sort in ASC order, False for DESC</param>
        /// <returns>The sorted collection</returns>
        public IQueryable<TSource> Sort(IQueryable<TSource> query, string sortColumn, bool sortAscending)
        {
            if (string.IsNullOrWhiteSpace(sortColumn))
            {
                return query.Sort(DefaultSortColumn(), DefaultSortDirection());
            }
            else
            {
                return query.Sort(sortColumn, sortAscending);
            }
        }

        /// <summary>
        /// Paginate the database collection
        /// </summary>
        /// <param name="query">The database collection to process</param>
        /// <param name="skip">How many records to skip</param>
        /// <param name="take">The page size</param>
        /// <returns>A page from the input collection</returns>
        public IQueryable<TSource> Paginate(IQueryable<TSource> query, int skip, int take)
        {
            return query.Skip(skip).Take(take);
        }

        /// <summary>
        /// Returns the number of records in the filtered collection
        /// </summary>
        /// <param name="query">The database collection to process</param>
        /// <param name="request">The client request</param>
        /// <returns>The number of records in the filtered collection</returns>
        public int Count(IQueryable<TSource> query, TableDisplayRequest request)
        {
            return query.Filter(request.Filters).Count();
        }

        /// <summary>
        /// Describes the TSink entity
        /// </summary>
        /// <returns>A list of columns and data types in TSink</returns>
        public IEnumerable<TableColumn> Columns()
        {
            return typeof(TSink)
                .GetProperties()
                .AsEnumerable()
                .Select(property =>
                {
                    var underlying = Nullable.GetUnderlyingType(property.PropertyType);
                    return new TableColumn
                    {
                        Name = property.Name,
                        Type = underlying == null ? property.PropertyType.Name : underlying.Name,
                        DefaultSortColumn = DefaultSortColumn() == property.Name,
                    };
                });
        }

        /// <summary>
        /// Converts the collection of TSource to a collection of TSink
        /// </summary>
        /// <param name="rows">The rows to convert</param>
        /// <returns>The converted rows</returns>
        public IEnumerable<TSink> Format(IEnumerable<TSource> rows)
        {
            return rows.Select(row => Format(row));
        }

        /// <summary>
        /// Converts a single TSource entity to TSink
        /// </summary>
        /// <param name="row">The row to convert</param>
        /// <returns>The converted row</returns>
        public abstract TSink Format(TSource row);

        /// <summary>
        /// Returns the name of the default sort column
        /// </summary>
        /// <returns>The name of the default sort column</returns>
        public abstract string DefaultSortColumn();

        /// <summary>
        /// Returns the default sort order
        /// </summary>
        /// <returns>True to sort in ASC order, False for DESC</returns>
        public virtual bool DefaultSortDirection()
        {
            return false;
        }
    }
}
