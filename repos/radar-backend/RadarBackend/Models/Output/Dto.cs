namespace RadarBackend.Models.Output
{
    /// <summary>
    /// All Dto objects that we use for grouping collections
    /// need to implement IEquatable and override GetHashCode
    /// otherwise the GroupBy method will not work.
    ///
    /// To make it easier and reduce the boilerplate, this
    /// abstract class can be inherited and used to specify
    /// which property should be treated as the unique
    /// identifier for the object.
    /// </summary>
    /// <typeparam name="T">The type of the Identity property</typeparam>
    public abstract class Dto<T> : IEquatable<Dto<T>>
    {
        public abstract T Identity();

        public bool Equals(Dto<T>? other)
        {
            var i = Identity();
            if (i == null && other == null)
            {
                return true;
            }
            else if (i == null || other == null)
            {
                return false;
            }
            else
            {
                return i.Equals(other.Identity());
            }
        }

        public override int GetHashCode()
        {
            var i = Identity();
            if (i == null)
            {
                return 0;
            }
            return i.GetHashCode();
        }

        public override bool Equals(object? other)
        {
            if (other is null)
                return false;
            if (ReferenceEquals(this, other))
                return true;
            if (GetType() != other.GetType())
                return false;
            return Equals((Dto<T>)other);
        }
    }
}
