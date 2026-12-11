package tj.util.consumers;

public interface TriConsumer<T, U, V> {

    void accept(T t, U u, V v);
}
