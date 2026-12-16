using System.Reflection;

namespace RadarBackend.Helpers
{
    public sealed class ObjectHelper
    {
        /// <summary>
        /// Make a shallow clone of T.
        ///
        /// This is useful when you need to keep al old copy
        /// of a database entity after it gets updated.
        /// </summary>
        /// <typeparam name="T">The type to clone. Must have a default constructor.</typeparam>
        /// <param name="source">The object to copy</param>
        /// <returns>The shallow clone of the source object</returns>
        public static T? ShallowClone<T>(T? source)
            where T : new()
        {
            if (source == null)
            {
                return default;
            }
            var copy = new T();
            var info = typeof(T).GetProperties(BindingFlags.Public | BindingFlags.Instance);
            foreach (var property in info)
            {
                if (property.CanWrite && property.CanRead)
                {
                    var value = property.GetValue(source);
                    property.SetValue(copy, value);
                }
            }
            return copy;
        }
    }
}
