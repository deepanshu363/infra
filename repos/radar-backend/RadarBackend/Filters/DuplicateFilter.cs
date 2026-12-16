using Microsoft.AspNetCore.Mvc.Filters;
using Microsoft.Data.SqlClient;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Exceptions.impl;

namespace RadarBackend.Filters
{
    /// <summary>
    /// This filter catches certain Sql exceptions
    /// and converts them to Conflict expections
    /// with a user friendly message.
    /// </summary>
    /// <param name="Label">The name of the item that could have a conflict. This will be displayed to the user.</param>
    public class DuplicateFilter(string Label) : ExceptionFilterAttribute
    {
        /// <summary>
        /// Overriden method used to handle database-related exceptions.
        /// </summary>
        /// <param name="context"></param>
        public override void OnException(ExceptionContext context)
        {
            if (context.Exception is DbUpdateException dbUpdateException)
            {
                // Check for specific SQL Server error numbers.
                // Inspect the inner exception for SqlException
                if (dbUpdateException.InnerException is SqlException sqlException)
                {
                    // 2601 - Violation of unique index
                    // 2627 - Violation of unique constraint
                    if (sqlException.Number == 2601 || sqlException.Number == 2627)
                    {
                        context.Exception = new ConflictException($"The requested {Label} is already in use.", sqlException);
                    }
                    // 547 - Foreign key violation
                    else if (sqlException.Number == 547)
                    {
                        context.Exception = new ConflictException($"The requested {Label} is in use and cannot be deleted.", sqlException);
                    }
                }
            }
        }
    }
}
