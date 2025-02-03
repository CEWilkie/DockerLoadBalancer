module io.github.cewilkie.dockerloadbalancer {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires java.base;
    requires java.sql;
    requires org.xerial.sqlitejdbc; // added

    opens io.github.cewilkie.dockerloadbalancer to javafx.fxml;
    exports io.github.cewilkie.dockerloadbalancer;
    exports io.github.cewilkie.dockerloadbalancer.loadbalancer;
    opens io.github.cewilkie.dockerloadbalancer.loadbalancer to javafx.fxml;
    exports io.github.cewilkie.dockerloadbalancer.userportal;
    opens io.github.cewilkie.dockerloadbalancer.userportal to javafx.fxml;
    exports io.github.cewilkie.dockerloadbalancer.universal;
    opens io.github.cewilkie.dockerloadbalancer.universal to javafx.fxml;
}
